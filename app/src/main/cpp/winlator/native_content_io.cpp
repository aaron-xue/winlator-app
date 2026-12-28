#include <jni.h>

#include <android/asset_manager.h>
#include <android/asset_manager_jni.h>
#include <android/log.h>
#include <lzma.h>
#include <zstd.h>

#include <algorithm>
#include <array>
#include <cerrno>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <functional>
#include <limits>
#include <memory>
#include <optional>
#include <string>
#include <string_view>
#include <unordered_set>
#include <vector>

#include <dirent.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <unistd.h>

namespace {

constexpr const char* kLogTag = "NativeContentIO";
constexpr size_t kBufferSize = 256 * 1024;

#define NATIVE_LOGE(...) __android_log_print(ANDROID_LOG_ERROR, kLogTag, __VA_ARGS__)
#define NATIVE_LOGW(...) __android_log_print(ANDROID_LOG_WARN, kLogTag, __VA_ARGS__)

std::string jstr(JNIEnv* env, jstring value) {
    if (!value) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (!chars) return {};
    std::string out(chars);
    env->ReleaseStringUTFChars(value, chars);
    return out;
}

bool mkdirs(std::string_view path) {
    if (path.empty()) return true;
    std::string current;
    current.reserve(path.size());

    size_t pos = 0;
    if (path[0] == '/') {
        current.push_back('/');
        pos = 1;
    }

    while (pos <= path.size()) {
        size_t next = path.find('/', pos);
        std::string_view part =
            path.substr(pos, next == std::string_view::npos ? path.size() - pos : next - pos);
        if (!part.empty()) {
            if (!current.empty() && current.back() != '/') current.push_back('/');
            current.append(part);
            if (::mkdir(current.c_str(), 0771) != 0 && errno != EEXIST) {
                return false;
            }
        }
        if (next == std::string_view::npos) break;
        pos = next + 1;
    }
    return true;
}

bool ensure_parent_dir(const std::string& path) {
    const size_t slash = path.find_last_of('/');
    if (slash == std::string::npos || slash == 0) return true;
    return mkdirs(std::string_view(path).substr(0, slash));
}

std::string join_path(const std::string& base, const std::string& rel) {
    if (base.empty()) return rel;
    if (base.back() == '/') return base + rel;
    return base + "/" + rel;
}

bool is_safe_relative_path(std::string_view path) {
    if (path.empty() || path[0] == '/') return false;
    size_t pos = 0;
    while (pos <= path.size()) {
        size_t next = path.find('/', pos);
        std::string_view part =
            path.substr(pos, next == std::string_view::npos ? path.size() - pos : next - pos);
        if (part == "..") return false;
        if (next == std::string_view::npos) break;
        pos = next + 1;
    }
    return true;
}

std::string clean_entry_name(std::string name) {
    while (name.rfind("./", 0) == 0) {
        name.erase(0, 2);
    }
    return name;
}

std::string trim_trailing_slashes(std::string path) {
    while (path.size() > 1 && path.back() == '/') {
        path.pop_back();
    }
    return path;
}

bool has_symlink_ancestor(
    const std::string& entry_name,
    const std::unordered_set<std::string>& symlink_entries) {
    if (symlink_entries.empty()) return false;
    std::string path = trim_trailing_slashes(entry_name);
    while (true) {
        if (symlink_entries.count(path)) return true;
        const size_t slash = path.find_last_of('/');
        if (slash == std::string::npos || slash == 0) break;
        path.resize(slash);
    }
    return false;
}

std::string parent_entry_name(const std::string& entry_name) {
    std::string normalized = trim_trailing_slashes(entry_name);
    const size_t slash = normalized.find_last_of('/');
    if (slash == std::string::npos) return {};
    return normalized.substr(0, slash);
}

uint64_t parse_tar_number(const char* field, size_t length) {
    if (length == 0) return 0;
    const unsigned char first = static_cast<unsigned char>(field[0]);
    if ((first & 0x80) != 0) {
        uint64_t value = first & 0x7f;
        for (size_t i = 1; i < length; ++i) {
            value = (value << 8) | static_cast<unsigned char>(field[i]);
        }
        return value;
    }

    size_t i = 0;
    while (i < length && (field[i] == ' ' || field[i] == '\0')) ++i;
    uint64_t value = 0;
    for (; i < length; ++i) {
        if (field[i] < '0' || field[i] > '7') break;
        value = (value << 3) + static_cast<uint64_t>(field[i] - '0');
    }
    return value;
}

std::string tar_string(const char* field, size_t length) {
    size_t n = 0;
    while (n < length && field[n] != '\0') ++n;
    return std::string(field, n);
}

std::string read_octal_record_string(std::string data) {
    while (!data.empty() && data.back() == '\0') data.pop_back();
    return data;
}

struct PaxValues {
    std::optional<std::string> path;
    std::optional<std::string> link_path;
};

PaxValues parse_pax(std::string_view data) {
    PaxValues values;
    size_t pos = 0;
    while (pos < data.size()) {
        size_t space = data.find(' ', pos);
        if (space == std::string_view::npos) break;
        size_t len = 0;
        for (size_t i = pos; i < space; ++i) {
            if (data[i] < '0' || data[i] > '9') {
                len = 0;
                break;
            }
            len = len * 10 + static_cast<size_t>(data[i] - '0');
        }
        if (len == 0 || pos + len > data.size()) break;
        std::string_view record = data.substr(space + 1, pos + len - space - 1);
        if (!record.empty() && record.back() == '\n') record.remove_suffix(1);
        size_t eq = record.find('=');
        if (eq != std::string_view::npos) {
            std::string_view key = record.substr(0, eq);
            std::string value(record.substr(eq + 1));
            if (key == "path") values.path = std::move(value);
            if (key == "linkpath") values.link_path = std::move(value);
        }
        pos += len;
    }
    return values;
}

class Reader {
public:
    virtual ~Reader() = default;
    virtual ssize_t read(uint8_t* out, size_t length) = 0;

    bool read_exact(uint8_t* out, size_t length) {
        size_t total = 0;
        while (total < length) {
            ssize_t n = read(out + total, length - total);
            if (n <= 0) return false;
            total += static_cast<size_t>(n);
        }
        return true;
    }

    bool skip(uint64_t amount) {
        uint8_t buffer[8192];
        while (amount > 0) {
            const size_t chunk = static_cast<size_t>(std::min<uint64_t>(amount, sizeof(buffer)));
            if (!read_exact(buffer, chunk)) return false;
            amount -= chunk;
        }
        return true;
    }
};

class FileReader final : public Reader {
public:
    explicit FileReader(std::string path) : file_(std::fopen(path.c_str(), "rb")) {
        if (file_) std::setvbuf(file_, nullptr, _IOFBF, kBufferSize);
    }
    ~FileReader() override {
        if (file_) std::fclose(file_);
    }
    bool ok() const { return file_ != nullptr; }
    ssize_t read(uint8_t* out, size_t length) override {
        if (!file_) return -1;
        size_t n = std::fread(out, 1, length, file_);
        if (n == 0 && std::ferror(file_)) return -1;
        return static_cast<ssize_t>(n);
    }

private:
    FILE* file_ = nullptr;
};

class AssetReader final : public Reader {
public:
    AssetReader(AAssetManager* manager, std::string path)
        : asset_(manager ? AAssetManager_open(manager, path.c_str(), AASSET_MODE_STREAMING) : nullptr) {}

    ~AssetReader() override {
        if (asset_) AAsset_close(asset_);
    }

    bool ok() const { return asset_ != nullptr; }

    ssize_t read(uint8_t* out, size_t length) override {
        if (!asset_) return -1;
        return AAsset_read(asset_, out, length);
    }

private:
    AAsset* asset_ = nullptr;
};

class Sink {
public:
    virtual ~Sink() = default;
    virtual bool write(const uint8_t* data, size_t length) = 0;
    virtual bool finish() = 0;
};

class FileWriter final : public Sink {
public:
    FileWriter(const std::string& path, bool nofollow) {
        int flags = O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC;
        if (nofollow) flags |= O_NOFOLLOW;
        int fd = ::open(
            path.c_str(),
            flags,
            0660);
        if (fd >= 0) file_ = ::fdopen(fd, "wb");
        if (file_) {
            std::setvbuf(file_, nullptr, _IOFBF, kBufferSize);
        } else if (fd >= 0) {
            ::close(fd);
        }
    }

    ~FileWriter() {
        close();
    }

    bool ok() const {
        return file_ != nullptr;
    }

    bool write(const uint8_t* data, size_t length) override {
        return file_ && std::fwrite(data, 1, length, file_) == length;
    }

    bool close() {
        if (!file_) return true;
        FILE* file = file_;
        file_ = nullptr;
        return std::fclose(file) == 0;
    }

    bool finish() override {
        return close();
    }

private:
    FILE* file_ = nullptr;
};

class XzReader final : public Reader {
public:
    explicit XzReader(std::unique_ptr<Reader> source) : source_(std::move(source)) {
        ok_ = lzma_stream_decoder(&strm_, UINT64_MAX, LZMA_CONCATENATED) == LZMA_OK;
    }
    ~XzReader() override {
        if (ok_) lzma_end(&strm_);
    }
    bool ok() const { return source_ != nullptr && ok_; }
    ssize_t read(uint8_t* out, size_t length) override {
        if (finished_) return 0;
        strm_.next_out = out;
        strm_.avail_out = length;

        while (strm_.avail_out > 0) {
            if (strm_.avail_in == 0 && !input_finished_) {
                ssize_t n = source_->read(input_.data(), input_.size());
                if (n < 0) return -1;
                if (n == 0) input_finished_ = true;
                strm_.next_in = input_.data();
                strm_.avail_in = static_cast<size_t>(std::max<ssize_t>(n, 0));
            }

            const size_t in_before = strm_.avail_in;
            const size_t out_before = length - strm_.avail_out;
            lzma_ret ret = lzma_code(&strm_, input_finished_ ? LZMA_FINISH : LZMA_RUN);
            if (ret == LZMA_STREAM_END) {
                finished_ = true;
                break;
            }
            if (ret != LZMA_OK) {
                NATIVE_LOGW("XZ decode failed: %d", static_cast<int>(ret));
                return -1;
            }
            if (strm_.avail_in == in_before && (length - strm_.avail_out) == out_before) {
                NATIVE_LOGW("XZ decoder stalled");
                return -1;
            }
        }
        return static_cast<ssize_t>(length - strm_.avail_out);
    }

private:
    std::unique_ptr<Reader> source_;
    lzma_stream strm_ = LZMA_STREAM_INIT;
    bool ok_ = false;
    std::vector<uint8_t> input_ = std::vector<uint8_t>(1 << 20);
    bool input_finished_ = false;
    bool finished_ = false;
};

class ZstdReader final : public Reader {
public:
    explicit ZstdReader(std::unique_ptr<Reader> source)
        : source_(std::move(source)), stream_(ZSTD_createDStream()) {
        if (stream_) {
            size_t rc = ZSTD_initDStream(stream_);
            if (ZSTD_isError(rc)) {
                ZSTD_freeDStream(stream_);
                stream_ = nullptr;
            }
        }
    }
    ~ZstdReader() override {
        if (stream_) ZSTD_freeDStream(stream_);
    }
    bool ok() const { return source_ != nullptr && stream_ != nullptr; }
    ssize_t read(uint8_t* out, size_t length) override {
        if (finished_) return 0;
        ZSTD_outBuffer output{out, length, 0};
        while (output.pos < output.size) {
            if (input_.pos == input_.size && !input_finished_) {
                ssize_t n = source_->read(input_storage_.data(), input_storage_.size());
                if (n < 0) return -1;
                if (n == 0) input_finished_ = true;
                input_ = ZSTD_inBuffer{input_storage_.data(), static_cast<size_t>(std::max<ssize_t>(n, 0)), 0};
            }
            size_t in_before = input_.pos;
            size_t out_before = output.pos;
            size_t rc = ZSTD_decompressStream(stream_, &output, &input_);
            if (ZSTD_isError(rc)) {
                NATIVE_LOGW("Zstd decode failed: %s", ZSTD_getErrorName(rc));
                return -1;
            }
            frame_finished_ = rc == 0;
            if (frame_finished_ && input_finished_ && input_.pos == input_.size) {
                finished_ = true;
                break;
            }
            if (input_finished_ && input_.pos == input_.size && output.pos == out_before && !frame_finished_) {
                NATIVE_LOGW("Zstd stream ended before frame completion");
                return -1;
            }
            if (input_.pos == in_before && output.pos == out_before) {
                NATIVE_LOGW("Zstd decoder stalled");
                return -1;
            }
        }
        return static_cast<ssize_t>(output.pos);
    }

private:
    std::unique_ptr<Reader> source_;
    ZSTD_DStream* stream_ = nullptr;
    std::vector<uint8_t> input_storage_ = std::vector<uint8_t>(ZSTD_DStreamInSize());
    ZSTD_inBuffer input_{nullptr, 0, 0};
    bool input_finished_ = false;
    bool finished_ = false;
    bool frame_finished_ = false;
};

class XzWriter final : public Sink {
public:
    XzWriter(std::unique_ptr<FileWriter> sink, uint32_t preset) : sink_(std::move(sink)) {
        if (!sink_ || !sink_->ok()) return;
        if (lzma_easy_encoder(&strm_, preset, LZMA_CHECK_CRC64) != LZMA_OK) {
            NATIVE_LOGW("lzma_easy_encoder failed");
            return;
        }
        ok_ = true;
    }

    ~XzWriter() override {
        if (ok_) lzma_end(&strm_);
    }

    bool ok() const { return ok_; }

    bool write(const uint8_t* data, size_t length) override {
        if (!ok_) return false;
        strm_.next_in = data;
        strm_.avail_in = length;
        while (strm_.avail_in > 0) {
            strm_.next_out = out_buffer_.data();
            strm_.avail_out = out_buffer_.size();
            lzma_ret ret = lzma_code(&strm_, LZMA_RUN);
            if (ret != LZMA_OK) return false;
            const size_t produced = out_buffer_.size() - strm_.avail_out;
            if (produced > 0 && !sink_->write(out_buffer_.data(), produced)) return false;
        }
        return true;
    }

    bool finish() override {
        if (!ok_) return false;
        while (true) {
            strm_.next_out = out_buffer_.data();
            strm_.avail_out = out_buffer_.size();
            lzma_ret ret = lzma_code(&strm_, LZMA_FINISH);
            const size_t produced = out_buffer_.size() - strm_.avail_out;
            if (produced > 0 && !sink_->write(out_buffer_.data(), produced)) return false;
            if (ret == LZMA_STREAM_END) break;
            if (ret != LZMA_OK) return false;
        }
        return sink_->finish();
    }

private:
    std::unique_ptr<FileWriter> sink_;
    lzma_stream strm_ = LZMA_STREAM_INIT;
    bool ok_ = false;
    std::vector<uint8_t> out_buffer_ = std::vector<uint8_t>(kBufferSize);
};

class ZstdWriter final : public Sink {
public:
    ZstdWriter(std::unique_ptr<FileWriter> sink, int level)
        : sink_(std::move(sink)), stream_(ZSTD_createCStream()) {
        if (!sink_ || !sink_->ok() || !stream_) return;
        if (ZSTD_isError(ZSTD_CCtx_setParameter(stream_, ZSTD_c_compressionLevel, level))) return;
        ok_ = true;
    }

    ~ZstdWriter() override {
        if (stream_) ZSTD_freeCStream(stream_);
    }

    bool ok() const { return ok_; }

    bool write(const uint8_t* data, size_t length) override {
        if (!ok_) return false;
        ZSTD_inBuffer input{data, length, 0};
        while (input.pos < input.size) {
            ZSTD_outBuffer output{out_buffer_.data(), out_buffer_.size(), 0};
            size_t ret = ZSTD_compressStream2(stream_, &output, &input, ZSTD_e_continue);
            if (ZSTD_isError(ret)) return false;
            if (output.pos > 0 && !sink_->write(out_buffer_.data(), output.pos)) return false;
        }
        return true;
    }

    bool finish() override {
        if (!ok_) return false;
        while (true) {
            ZSTD_outBuffer output{out_buffer_.data(), out_buffer_.size(), 0};
            size_t remaining = ZSTD_compressStream2(stream_, &output, nullptr, ZSTD_e_end);
            if (ZSTD_isError(remaining)) return false;
            if (output.pos > 0 && !sink_->write(out_buffer_.data(), output.pos)) return false;
            if (remaining == 0) break;
        }
        return sink_->finish();
    }

private:
    std::unique_ptr<FileWriter> sink_;
    ZSTD_CStream* stream_ = nullptr;
    bool ok_ = false;
    std::vector<uint8_t> out_buffer_ =
        std::vector<uint8_t>(std::max<size_t>(kBufferSize, ZSTD_CStreamOutSize()));
};

class CountingReader final : public Reader {
public:
    explicit CountingReader(std::unique_ptr<Reader> inner) : inner_(std::move(inner)) {}

    ssize_t read(uint8_t* out, size_t length) override {
        ssize_t n = inner_->read(out, length);
        if (n > 0) count_ += static_cast<uint64_t>(n);
        return n;
    }

    uint64_t count() const { return count_; }

private:
    std::unique_ptr<Reader> inner_;
    uint64_t count_ = 0;
};

class PeekableReader final : public Reader {
public:
    explicit PeekableReader(std::unique_ptr<Reader> inner) : inner_(std::move(inner)) {}

    const std::vector<uint8_t>& peek(size_t length) {
        while (peek_.size() < length && !eof_) {
            uint8_t buffer[8192];
            ssize_t n = inner_->read(buffer, sizeof(buffer));
            if (n <= 0) {
                eof_ = true;
                break;
            }
            peek_.insert(peek_.end(), buffer, buffer + n);
        }
        return peek_;
    }

    ssize_t read(uint8_t* out, size_t length) override {
        if (peek_pos_ < peek_.size()) {
            const size_t available = peek_.size() - peek_pos_;
            const size_t n = std::min(length, available);
            std::memcpy(out, peek_.data() + peek_pos_, n);
            peek_pos_ += n;
            return static_cast<ssize_t>(n);
        }
        return inner_->read(out, length);
    }

private:
    std::unique_ptr<Reader> inner_;
    std::vector<uint8_t> peek_;
    size_t peek_pos_ = 0;
    bool eof_ = false;
};

class JavaStreamProgressListener {
public:
    JavaStreamProgressListener(JNIEnv* env, jobject listener) : env_(env), listener_(listener) {
        if (!listener_) return;
        jclass cls = env_->FindClass("com/winlator/core/NativeContentIO$StreamProgressListener");
        if (!cls) return;
        on_progress_ = env_->GetMethodID(cls, "onProgress", "(F)V");
        is_active_ = env_->GetMethodID(cls, "isActive", "()Z");
        enabled_ = on_progress_ != nullptr && is_active_ != nullptr;
    }

    bool enabled() const { return enabled_; }

    void onProgress(float fraction) {
        if (!enabled_) return;
        env_->CallVoidMethod(listener_, on_progress_, static_cast<jfloat>(fraction));
        if (env_->ExceptionCheck()) env_->ExceptionClear();
    }

    bool isActive() {
        if (!enabled_) return true;
        jboolean active = env_->CallBooleanMethod(listener_, is_active_);
        if (env_->ExceptionCheck()) {
            env_->ExceptionClear();
            return false;
        }
        return active == JNI_TRUE;
    }

private:
    JNIEnv* env_;
    jobject listener_;
    jmethodID on_progress_ = nullptr;
    jmethodID is_active_ = nullptr;
    bool enabled_ = false;
};

class JavaExtractListener {
public:
    JavaExtractListener(JNIEnv* env, jobject listener) : env_(env), listener_(listener) {
        if (!listener_) return;
        jclass listener_cls =
            env_->FindClass("com/winlator/core/TarCompressorUtils$OnExtractFileListener");
        if (!listener_cls) return;
        on_extract_ =
            env_->GetMethodID(listener_cls, "onExtractFile", "(Ljava/io/File;J)Ljava/io/File;");

        jclass file_cls = env_->FindClass("java/io/File");
        if (!file_cls) return;
        file_class_ = static_cast<jclass>(env_->NewLocalRef(file_cls));
        file_ctor_ = env_->GetMethodID(file_class_, "<init>", "(Ljava/lang/String;)V");
        get_path_ = env_->GetMethodID(file_class_, "getPath", "()Ljava/lang/String;");

        enabled_ = file_class_ && file_ctor_ && get_path_ && on_extract_;
    }

    std::optional<std::string> map(const std::string& destination, int64_t size) {
        if (!listener_) return destination;
        if (!enabled_) return std::nullopt;

        jstring path = env_->NewStringUTF(destination.c_str());
        jobject file = env_->NewObject(file_class_, file_ctor_, path);
        env_->DeleteLocalRef(path);
        jobject mapped =
            env_->CallObjectMethod(listener_, on_extract_, file, static_cast<jlong>(size));
        env_->DeleteLocalRef(file);
        if (env_->ExceptionCheck()) return std::nullopt;
        if (!mapped) return std::nullopt;

        auto mapped_path = static_cast<jstring>(env_->CallObjectMethod(mapped, get_path_));
        env_->DeleteLocalRef(mapped);
        if (env_->ExceptionCheck() || !mapped_path) return std::nullopt;
        std::string result = jstr(env_, mapped_path);
        env_->DeleteLocalRef(mapped_path);
        return result;
    }

private:
    JNIEnv* env_;
    jobject listener_;
    jclass file_class_ = nullptr;
    jmethodID file_ctor_ = nullptr;
    jmethodID get_path_ = nullptr;
    jmethodID on_extract_ = nullptr;
    bool enabled_ = false;
};

bool read_payload(Reader& reader, uint64_t size, std::string* out) {
    if (size > 64 * 1024 * 1024) return false;
    out->assign(static_cast<size_t>(size), '\0');
    if (size > 0 && !reader.read_exact(reinterpret_cast<uint8_t*>(out->data()), static_cast<size_t>(size))) {
        return false;
    }
    const uint64_t padding = (512 - (size % 512)) % 512;
    return reader.skip(padding);
}

bool extract_tar(
    Reader& reader,
    const std::string& destination,
    JNIEnv* env,
    jobject listener,
    bool enforce_safe_symlinks,
    const std::function<bool()>& tick = nullptr) {
    JavaExtractListener java_listener(env, listener);
    std::vector<uint8_t> header(512);
    std::optional<std::string> next_name;
    std::optional<std::string> next_link;
    std::unordered_set<std::string> symlink_entries;

    std::vector<uint8_t> file_buffer(kBufferSize);
    std::unordered_set<std::string> created_dirs;
    const auto mkdirs_cached = [&](std::string_view dir) -> bool {
        if (dir.empty()) return true;
        if (created_dirs.find(std::string(dir)) != created_dirs.end()) return true;
        std::string current;
        current.reserve(dir.size());
        size_t pos = 0;
        if (dir[0] == '/') {
            current.push_back('/');
            pos = 1;
        }
        while (pos <= dir.size()) {
            size_t next = dir.find('/', pos);
            std::string_view part =
                dir.substr(pos, next == std::string_view::npos ? dir.size() - pos : next - pos);
            if (!part.empty()) {
                if (!current.empty() && current.back() != '/') current.push_back('/');
                current.append(part);
                if (created_dirs.insert(current).second) {
                    if (::mkdir(current.c_str(), 0771) != 0 && errno != EEXIST) return false;
                }
            }
            if (next == std::string_view::npos) break;
            pos = next + 1;
        }
        return true;
    };
    const auto ensure_parent_cached = [&](const std::string& path) -> bool {
        const size_t slash = path.find_last_of('/');
        if (slash == std::string::npos || slash == 0) return true;
        return mkdirs_cached(std::string_view(path).substr(0, slash));
    };

    while (true) {
        if (!reader.read_exact(header.data(), header.size())) return false;
        bool all_zero = true;
        for (uint8_t b : header) {
            if (b != 0) {
                all_zero = false;
                break;
            }
        }
        if (all_zero) return true;
        if (tick && !tick()) return false;

        auto* h = reinterpret_cast<const char*>(header.data());
        std::string name = tar_string(h, 100);
        std::string prefix = tar_string(h + 345, 155);
        if (!prefix.empty()) name = prefix + "/" + name;
        std::string link_name = tar_string(h + 157, 100);
        const uint64_t size = parse_tar_number(h + 124, 12);
        const uint32_t mode = static_cast<uint32_t>(parse_tar_number(h + 100, 8));
        const char type = h[156] == '\0' ? '0' : h[156];

        if (type == 'L' || type == 'K') {
            std::string payload;
            if (!read_payload(reader, size, &payload)) return false;
            if (type == 'L') next_name = clean_entry_name(read_octal_record_string(std::move(payload)));
            if (type == 'K') next_link = read_octal_record_string(std::move(payload));
            continue;
        }

        if (type == 'x' || type == 'g') {
            std::string payload;
            if (!read_payload(reader, size, &payload)) return false;
            if (type == 'x') {
                PaxValues pax = parse_pax(payload);
                if (pax.path) next_name = clean_entry_name(*pax.path);
                if (pax.link_path) next_link = *pax.link_path;
            }
            continue;
        }

        if (next_name) {
            name = *next_name;
            next_name.reset();
        } else {
            name = clean_entry_name(std::move(name));
        }
        if (next_link) {
            link_name = *next_link;
            next_link.reset();
        }

        const uint64_t padding = (512 - (size % 512)) % 512;
        if (!is_safe_relative_path(name)) {
            if (!reader.skip(size + padding)) return false;
            continue;
        }

        const bool is_symlink = type == '2';
        if (!is_symlink && has_symlink_ancestor(name, symlink_entries)) {
            NATIVE_LOGW("skipping archive entry under symlink: %s", name.c_str());
            if (!reader.skip(size + padding)) return false;
            continue;
        }

        std::string out_path = join_path(destination, name);
        auto mapped = java_listener.map(out_path, static_cast<int64_t>(size));
        if (!mapped) {
            if (!reader.skip(size + padding)) return false;
            continue;
        }
        out_path = std::move(*mapped);

        if (type == '5') {
            if (!mkdirs_cached(out_path)) return false;
        } else if (type == '2') {
            // Wine prefixes legitimately use links like c: -> ../drive_c and z: -> /.
            // Allow the link itself, but never extract later archive entries through it.
            std::string parent_name = parent_entry_name(name);
            if (!parent_name.empty() && has_symlink_ancestor(parent_name, symlink_entries)) {
                NATIVE_LOGW("skipping symlink under symlinked parent: %s", name.c_str());
                if (!reader.skip(size + padding)) return false;
                continue;
            }
            if (!ensure_parent_cached(out_path)) return false;
            ::unlink(out_path.c_str());
            if (::symlink(link_name.c_str(), out_path.c_str()) != 0 && errno != EEXIST) {
                NATIVE_LOGW("symlink failed for %s: %s", out_path.c_str(), std::strerror(errno));
            }
            symlink_entries.insert(trim_trailing_slashes(name));
        } else if (type == '0' || type == '\0') {
            if (!ensure_parent_cached(out_path)) return false;
            FileWriter out(out_path, enforce_safe_symlinks);
            if (!out.ok()) return false;

            uint64_t remaining = size;
            bool ok = true;
            while (remaining > 0) {
                const size_t chunk = static_cast<size_t>(std::min<uint64_t>(remaining, file_buffer.size()));
                if (!reader.read_exact(file_buffer.data(), chunk)) {
                    ok = false;
                    break;
                }
                if (!out.write(file_buffer.data(), chunk)) {
                    ok = false;
                    break;
                }
                remaining -= chunk;
                if (tick && !tick()) {
                    ok = false;
                    break;
                }
            }
            if (!out.close()) ok = false;
            if (!ok) return false;
            if ((mode & 0111) != 0) ::chmod(out_path.c_str(), 0771);
            if (!reader.skip(padding)) return false;
            continue;
        } else if (type == '1') {
            if (!ensure_parent_cached(out_path)) return false;
            ::unlink(out_path.c_str());
            std::string clean_link_name = clean_entry_name(link_name);
            if (!is_safe_relative_path(clean_link_name)) {
                if (!reader.skip(size + padding)) return false;
                continue;
            }
            if (has_symlink_ancestor(clean_link_name, symlink_entries)) {
                NATIVE_LOGW("skipping hard link through symlink ancestor: %s", clean_link_name.c_str());
                if (!reader.skip(size + padding)) return false;
                continue;
            }
            std::string link_path = join_path(destination, clean_link_name);
            if (::link(link_path.c_str(), out_path.c_str()) != 0) {
                NATIVE_LOGW("hard link failed for %s: %s", out_path.c_str(), std::strerror(errno));
            }
        }

        if (!reader.skip(size + padding)) return false;
        if (type == '5') ::chmod(out_path.c_str(), 0771);
    }
}

constexpr uint64_t kMaxReadSize = 256ULL * 1024 * 1024;

std::string base_name(const std::string& path) {
    const size_t slash = path.find_last_of('/');
    if (slash == std::string::npos) return path;
    if (slash + 1 == path.size()) return {};
    return path.substr(slash + 1);
}

uint64_t file_size(const std::string& path) {
    struct stat st;
    if (::stat(path.c_str(), &st) != 0 || st.st_size < 0) return 0;
    return static_cast<uint64_t>(st.st_size);
}

void write_tar_octal(char* field, size_t length, uint64_t value) {
    std::memset(field, ' ', length);
    char buffer[64];
    int n = std::snprintf(buffer, sizeof(buffer), "%llo", static_cast<unsigned long long>(value));
    if (n <= 0) return;
    size_t digits = static_cast<size_t>(n);
    if (digits > length - 1) digits = length - 1;
    std::memcpy(field + (length - digits), buffer + (static_cast<size_t>(n) - digits), digits);
}

void write_tar_checksum(char* header) {
    std::memset(header + 148, ' ', 8);
    uint64_t sum = 0;
    for (int i = 0; i < 512; ++i) sum += static_cast<unsigned char>(header[i]);
    char buffer[16];
    int n = std::snprintf(buffer, sizeof(buffer), "%06llo", static_cast<unsigned long long>(sum));
    std::memcpy(header + 148, buffer, static_cast<size_t>(n));
    header[148 + n] = '\0';
    header[148 + n + 1] = ' ';
}

bool split_ustar_name(std::string name, std::string* prefix, std::string* filename) {
    bool trailing_slash = name.size() > 1 && name.back() == '/';
    if (trailing_slash) name.pop_back();

    if (name.size() <= 100) {
        prefix->clear();
        *filename = name;
        if (trailing_slash) filename->push_back('/');
        return true;
    }
    if (name.size() > 255) return false;

    const size_t min_prefix = name.size() - 100;
    const size_t max_prefix = std::min<size_t>(155, name.size() - 1);
    for (size_t p = max_prefix; p >= min_prefix; --p) {
        if (name[p] == '/') {
            *prefix = name.substr(0, p);
            *filename = name.substr(p + 1);
            if (trailing_slash) filename->push_back('/');
            return true;
        }
        if (p == 0) break;
    }
    return false;
}

bool write_tar_header(
    Sink& sink,
    const std::string& name,
    char type,
    uint64_t size,
    uint32_t mode,
    const std::string& linkname) {
    std::string prefix;
    std::string filename;
    if (!split_ustar_name(name, &prefix, &filename)) return false;

    std::array<uint8_t, 512> header{};
    char* h = reinterpret_cast<char*>(header.data());
    std::memcpy(h, filename.c_str(), std::min<size_t>(filename.size(), 100));
    write_tar_octal(h + 100, 8, mode & 07777);
    write_tar_octal(h + 108, 8, 0);
    write_tar_octal(h + 116, 8, 0);
    write_tar_octal(h + 124, 12, size);
    write_tar_octal(h + 136, 12, 0);
    h[156] = type;
    std::memcpy(h + 157, linkname.c_str(), std::min<size_t>(linkname.size(), 100));
    std::memcpy(h + 257, "ustar", 5);
    h[262] = '\0';
    h[263] = '0';
    h[264] = '0';
    write_tar_checksum(h);
    return sink.write(header.data(), header.size());
}

bool write_gnu_long_name_entry(Sink& sink, char type, const std::string& value) {
    std::array<uint8_t, 512> header{};
    char* h = reinterpret_cast<char*>(header.data());
    std::memcpy(h, "././@LongLink", 13);
    write_tar_octal(h + 100, 8, 0644);
    write_tar_octal(h + 124, 12, value.size() + 1);
    h[156] = type;
    std::memcpy(h + 257, "ustar", 5);
    h[262] = '\0';
    h[263] = '0';
    h[264] = '0';
    write_tar_checksum(h);
    if (!sink.write(header.data(), header.size())) return false;

    std::vector<uint8_t> body(((value.size() + 1 + 511) / 512) * 512, 0);
    std::memcpy(body.data(), value.data(), value.size());
    return sink.write(body.data(), body.size());
}

bool write_tar_entry(
    Sink& sink,
    std::string name,
    char type,
    uint64_t size,
    uint32_t mode,
    std::string linkname = "") {
    if (linkname.size() > 100) {
        if (!write_gnu_long_name_entry(sink, 'K', linkname)) return false;
        linkname.clear();
    }
    std::string prefix;
    std::string filename;
    if (!split_ustar_name(name, &prefix, &filename)) {
        if (!write_gnu_long_name_entry(sink, 'L', name)) return false;
        name.resize(100);
    }
    return write_tar_header(sink, name, type, size, mode, linkname);
}

const std::array<uint8_t, 512>& zero_padding() {
    static const std::array<uint8_t, 512> pad{};
    return pad;
}

bool add_file_to_tar(Sink& sink, const std::string& path, const std::string& entry_name) {
    FileReader in(path);
    if (!in.ok()) return false;
    struct stat st;
    if (::stat(path.c_str(), &st) != 0) return false;
    const uint64_t size = st.st_size >= 0 ? static_cast<uint64_t>(st.st_size) : 0;
    if (!write_tar_entry(sink, entry_name, '0', size, static_cast<uint32_t>(st.st_mode))) return false;

    std::vector<uint8_t> buffer(kBufferSize);
    uint64_t remaining = size;
    while (remaining > 0) {
        const size_t chunk = static_cast<size_t>(std::min<uint64_t>(remaining, buffer.size()));
        if (!in.read_exact(buffer.data(), chunk)) return false;
        if (!sink.write(buffer.data(), chunk)) return false;
        remaining -= chunk;
    }
    const uint64_t padding = (512 - (size % 512)) % 512;
    if (padding > 0 && !sink.write(zero_padding().data(), padding)) return false;
    return true;
}

bool add_directory_to_tar(Sink& sink, const std::string& dir_path, const std::string& entry_prefix) {
    DIR* dir = ::opendir(dir_path.c_str());
    if (!dir) return false;
    std::vector<std::string> entries;
    struct dirent* de;
    while ((de = ::readdir(dir)) != nullptr) {
        if (std::strcmp(de->d_name, ".") == 0 || std::strcmp(de->d_name, "..") == 0) continue;
        entries.emplace_back(de->d_name);
    }
    ::closedir(dir);
    std::sort(entries.begin(), entries.end());

    for (const std::string& entry : entries) {
        std::string full = join_path(dir_path, entry);
        std::string entry_name = entry_prefix + entry;
        struct stat st;
        if (::lstat(full.c_str(), &st) != 0) continue;
        if (S_ISLNK(st.st_mode)) {
            char target[4096];
            ssize_t n = ::readlink(full.c_str(), target, sizeof(target) - 1);
            if (n < 0) continue;
            if (!write_tar_entry(sink, entry_name, '2', 0, 0777, std::string(target, n))) return false;
        } else if (S_ISDIR(st.st_mode)) {
            if (!write_tar_entry(sink, entry_name + "/", '5', 0, static_cast<uint32_t>(st.st_mode))) return false;
            if (!add_directory_to_tar(sink, full, entry_name + "/")) return false;
        } else if (S_ISREG(st.st_mode)) {
            if (!add_file_to_tar(sink, full, entry_name)) return false;
        }
    }
    return true;
}

bool build_tar(Sink& sink, const std::vector<std::string>& sources, bool skip_first_entry) {
    for (const std::string& source : sources) {
        struct stat st;
        if (::lstat(source.c_str(), &st) != 0) return false;
        std::string entry = base_name(source);
        if (S_ISLNK(st.st_mode)) {
            char target[4096];
            ssize_t n = ::readlink(source.c_str(), target, sizeof(target) - 1);
            if (n < 0) return false;
            if (!write_tar_entry(sink, entry, '2', 0, 0777, std::string(target, n))) return false;
        } else if (S_ISDIR(st.st_mode)) {
            std::string prefix;
            if (!skip_first_entry) {
                prefix = entry + "/";
                if (!write_tar_entry(sink, prefix, '5', 0, static_cast<uint32_t>(st.st_mode))) return false;
            }
            if (!add_directory_to_tar(sink, source, prefix)) return false;
        } else if (S_ISREG(st.st_mode)) {
            if (!add_file_to_tar(sink, source, entry)) return false;
        }
    }
    return true;
}

bool path_matches(
    const std::string& entry_name,
    const std::string& local_path,
    bool suffix,
    bool prefix) {
    if (suffix) {
        return entry_name.size() >= local_path.size() &&
               entry_name.compare(entry_name.size() - local_path.size(), local_path.size(), local_path) == 0;
    }
    if (prefix) {
        return entry_name.size() >= local_path.size() &&
               entry_name.compare(0, local_path.size(), local_path) == 0;
    }
    return entry_name == local_path;
}

bool read_tar_file(
    Reader& reader,
    const std::string& local_path,
    bool suffix,
    bool prefix,
    std::vector<uint8_t>* out) {
    std::vector<uint8_t> header(512);
    std::optional<std::string> next_name;
    std::optional<std::string> next_link;

    while (true) {
        if (!reader.read_exact(header.data(), header.size())) return false;
        bool all_zero = true;
        for (uint8_t b : header) {
            if (b != 0) {
                all_zero = false;
                break;
            }
        }
        if (all_zero) return false;

        auto* h = reinterpret_cast<const char*>(header.data());
        std::string name = tar_string(h, 100);
        std::string prefix_field = tar_string(h + 345, 155);
        if (!prefix_field.empty()) name = prefix_field + "/" + name;
        const uint64_t size = parse_tar_number(h + 124, 12);
        const char type = h[156] == '\0' ? '0' : h[156];

        if (type == 'L' || type == 'K') {
            std::string payload;
            if (!read_payload(reader, size, &payload)) return false;
            if (type == 'L') next_name = clean_entry_name(read_octal_record_string(std::move(payload)));
            if (type == 'K') next_link = read_octal_record_string(std::move(payload));
            continue;
        }
        if (type == 'x' || type == 'g') {
            std::string payload;
            if (!read_payload(reader, size, &payload)) return false;
            if (type == 'x') {
                PaxValues pax = parse_pax(payload);
                if (pax.path) next_name = clean_entry_name(*pax.path);
                if (pax.link_path) next_link = *pax.link_path;
            }
            continue;
        }

        if (next_name) {
            name = *next_name;
            next_name.reset();
        } else {
            name = clean_entry_name(std::move(name));
        }
        if (next_link) next_link.reset();

        const uint64_t padding = (512 - (size % 512)) % 512;
        if ((type == '0' || type == '\0') && path_matches(name, local_path, suffix, prefix)) {
            if (size > kMaxReadSize) return false;
            out->assign(static_cast<size_t>(size), '\0');
            if (size > 0 && !reader.read_exact(out->data(), static_cast<size_t>(size))) return false;
            return true;
        }
        if (!reader.skip(size + padding)) return false;
    }
}

}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_winlator_core_NativeContentIO_nativeExtractArchive(
    JNIEnv* env, jclass, jint type, jstring jsource, jstring jdestination, jobject listener) {
    std::string source = jstr(env, jsource);
    std::string destination = jstr(env, jdestination);
    if (source.empty() || destination.empty()) return JNI_FALSE;
    if (!mkdirs(destination)) return JNI_FALSE;

    bool ok = false;
    if (type == 0) {
        auto raw = std::make_unique<FileReader>(source);
        if (!raw->ok()) return JNI_FALSE;
        XzReader reader(std::move(raw));
        ok = reader.ok() && extract_tar(reader, destination, env, listener, true);
    } else if (type == 1) {
        auto raw = std::make_unique<FileReader>(source);
        if (!raw->ok()) return JNI_FALSE;
        ZstdReader reader(std::move(raw));
        ok = reader.ok() && extract_tar(reader, destination, env, listener, true);
    }
    if (!ok && env->ExceptionCheck()) return JNI_FALSE;
    return ok ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_winlator_core_NativeContentIO_nativeCompress(
    JNIEnv* env,
    jclass,
    jint type,
    jobjectArray jsources,
    jstring jdestination,
    jint level) {
    std::string destination = jstr(env, jdestination);
    if (destination.empty() || !jsources) return JNI_FALSE;

    jsize count = env->GetArrayLength(jsources);
    if (count <= 0) return JNI_FALSE;
    std::vector<std::string> sources;
    sources.reserve(static_cast<size_t>(count));
    for (jsize i = 0; i < count; ++i) {
        jstring jsource = static_cast<jstring>(env->GetObjectArrayElement(jsources, i));
        sources.push_back(jstr(env, jsource));
        if (jsource) env->DeleteLocalRef(jsource);
    }
    if (sources.empty()) return JNI_FALSE;
    for (const std::string& s : sources) {
        if (s.empty()) return JNI_FALSE;
    }

    const bool skip_first_entry = sources.size() == 1 && base_name(sources[0]) == ".";

    auto file_sink = std::make_unique<FileWriter>(destination, false);
    if (!file_sink->ok()) return JNI_FALSE;

    bool ok = false;
    if (type == 0) {
        XzWriter writer(std::move(file_sink), level < 0 ? 0u : static_cast<uint32_t>(level));
        ok = writer.ok() && build_tar(writer, sources, skip_first_entry) && writer.finish();
    } else if (type == 1) {
        ZstdWriter writer(std::move(file_sink), level);
        ok = writer.ok() && build_tar(writer, sources, skip_first_entry) && writer.finish();
    }
    return ok ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_winlator_core_NativeContentIO_nativeReadFile(
    JNIEnv* env,
    jclass,
    jint type,
    jstring jsource,
    jstring jlocal_path) {
    std::string source = jstr(env, jsource);
    std::string local_path = jstr(env, jlocal_path);
    if (source.empty() || local_path.empty()) return nullptr;

    const bool suffix = local_path.front() == '*';
    const bool prefix = !suffix && local_path.back() == '*';
    local_path.erase(std::remove(local_path.begin(), local_path.end(), '*'), local_path.end());
    if (local_path.empty()) return nullptr;

    auto raw = std::make_unique<FileReader>(source);
    if (!raw->ok()) return nullptr;

    std::vector<uint8_t> data;
    bool ok = false;
    if (type == 0) {
        XzReader reader(std::move(raw));
        ok = reader.ok() && read_tar_file(reader, local_path, suffix, prefix, &data);
    } else if (type == 1) {
        ZstdReader reader(std::move(raw));
        ok = reader.ok() && read_tar_file(reader, local_path, suffix, prefix, &data);
    }
    if (!ok) return nullptr;

    jbyteArray result = env->NewByteArray(static_cast<jsize>(data.size()));
    if (result && !data.empty()) {
        env->SetByteArrayRegion(result, 0, static_cast<jsize>(data.size()),
                                reinterpret_cast<const jbyte*>(data.data()));
    }
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_winlator_core_NativeContentIO_nativeExtractStream(
    JNIEnv* env,
    jclass,
    jint type,
    jstring jsource,
    jstring jdestination_dir,
    jstring jbase_name,
    jobject progress_listener) {
    constexpr jint kResultOk = 0;
    constexpr jint kResultCancelled = 1;
    constexpr jint kResultError = -1;

    std::string source = jstr(env, jsource);
    std::string destination_dir = jstr(env, jdestination_dir);
    std::string base = jstr(env, jbase_name);
    if (source.empty() || destination_dir.empty() || base.empty()) return kResultError;
    if (!mkdirs(destination_dir)) return kResultError;

    auto raw = std::make_unique<FileReader>(source);
    if (!raw->ok()) return kResultError;
    auto counting = std::make_unique<CountingReader>(std::move(raw));
    CountingReader* counting_ptr = counting.get();

    std::unique_ptr<Reader> decompressed;
    if (type == 0) {
        auto xz = std::make_unique<XzReader>(std::move(counting));
        if (!xz->ok()) return kResultError;
        decompressed = std::move(xz);
    } else if (type == 1) {
        auto zstd = std::make_unique<ZstdReader>(std::move(counting));
        if (!zstd->ok()) return kResultError;
        decompressed = std::move(zstd);
    } else {
        return kResultError;
    }

    const uint64_t total = file_size(source);
    JavaStreamProgressListener stream_listener(env, progress_listener);
    bool cancelled = false;
    auto tick = [&]() -> bool {
        if (!stream_listener.enabled()) return true;
        const double fraction = total > 0 ? static_cast<double>(counting_ptr->count()) / static_cast<double>(total) : 1.0;
        stream_listener.onProgress(static_cast<float>(fraction));
        if (!stream_listener.isActive()) {
            cancelled = true;
            return false;
        }
        return true;
    };

    PeekableReader peekable(std::move(decompressed));
    const std::vector<uint8_t>& head = peekable.peek(512);
    const bool is_tar =
        head.size() >= 512 && std::memcmp(head.data() + 257, "ustar", 5) == 0;

    bool ok = false;
    if (is_tar) {
        ok = extract_tar(peekable, destination_dir, env, nullptr, true, tick);
    } else {
        std::string out_path = join_path(destination_dir, base);
        if (!ensure_parent_dir(out_path)) return kResultError;
        FileWriter out(out_path, true);
        if (!out.ok()) return kResultError;
        std::vector<uint8_t> buffer(kBufferSize);
        ok = true;
        while (true) {
            ssize_t n = peekable.read(buffer.data(), buffer.size());
            if (n < 0) {
                ok = false;
                break;
            }
            if (n == 0) break;
            if (!out.write(buffer.data(), static_cast<size_t>(n))) {
                ok = false;
                break;
            }
            if (!tick()) {
                ok = false;
                break;
            }
        }
        if (ok) ok = out.finish();
    }

    if (cancelled) return kResultCancelled;
    return ok ? kResultOk : kResultError;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_winlator_core_NativeContentIO_nativeExtractAsset(
    JNIEnv* env,
    jclass,
    jint type,
    jobject jasset_manager,
    jstring jasset_file,
    jstring jdestination,
    jobject listener) {
    AAssetManager* manager = AAssetManager_fromJava(env, jasset_manager);
    std::string asset_file = jstr(env, jasset_file);
    std::string destination = jstr(env, jdestination);
    if (!manager || asset_file.empty() || destination.empty()) return JNI_FALSE;
    if (!mkdirs(destination)) return JNI_FALSE;

    bool ok = false;
    if (type == 0) {
        auto raw = std::make_unique<AssetReader>(manager, asset_file);
        if (!raw->ok()) return JNI_FALSE;
        XzReader reader(std::move(raw));
        ok = reader.ok() && extract_tar(reader, destination, env, listener, false);
    } else if (type == 1) {
        auto raw = std::make_unique<AssetReader>(manager, asset_file);
        if (!raw->ok()) return JNI_FALSE;
        ZstdReader reader(std::move(raw));
        ok = reader.ok() && extract_tar(reader, destination, env, listener, false);
    }
    if (!ok && env->ExceptionCheck()) return JNI_FALSE;
    return ok ? JNI_TRUE : JNI_FALSE;
}