#include <vulkan/vulkan.h>

#include <adrenotools/driver.h>
#include <android/api-level.h>
#include <android/log.h>
#include <dlfcn.h>
#include <jni.h>
#include <libgen.h>
#include <limits.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>

#define LOG_TAG "WinlatorVulkan"
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LIBVULKAN_PATH "/system/lib64/libvulkan.so"

static char *jstring_to_utf(JNIEnv *env, jstring value) {
    if (!value) return NULL;
    const char *chars = (*env)->GetStringUTFChars(env, value, NULL);
    if (!chars) return NULL;
    char *copy = strdup(chars);
    (*env)->ReleaseStringUTFChars(env, value, chars);
    return copy;
}

// Resolves the user-installed adrenotools driver identifier (e.g. "turnip",
// "vortek") into the absolute path of its libvulkan .so, using the same Java
// helper the Vortek renderer relies on (GeneralComponents.getDefinitivePath).
static char *get_libvulkan_path(JNIEnv *env, jobject context, const char *driver_name) {
    if (!context || !driver_name) return NULL;

    jclass gen_class = (*env)->FindClass(env, "com/winlator/core/GeneralComponents");
    if (!gen_class) { (*env)->ExceptionClear(env); return NULL; }

    jclass type_class = (*env)->FindClass(env, "com/winlator/core/GeneralComponents$Type");
    if (!type_class) { (*env)->ExceptionClear(env); return NULL; }

    jfieldID type_field = (*env)->GetStaticFieldID(
        env, type_class, "ADRENOTOOLS_DRIVER", "Lcom/winlator/core/GeneralComponents$Type;");
    if (!type_field) { (*env)->ExceptionClear(env); return NULL; }

    jobject type_obj = (*env)->GetStaticObjectField(env, type_class, type_field);
    if (!type_obj) { (*env)->ExceptionClear(env); return NULL; }

    jmethodID method = (*env)->GetStaticMethodID(
        env, gen_class, "getDefinitivePath",
        "(Lcom/winlator/core/GeneralComponents$Type;Landroid/content/Context;Ljava/lang/String;)Ljava/lang/String;");
    if (!method) { (*env)->ExceptionClear(env); return NULL; }

    jstring driver_name_j = (*env)->NewStringUTF(env, driver_name);
    jstring path = (jstring)(*env)->CallStaticObjectMethod(env, gen_class, method, type_obj,
                                                           context, driver_name_j);
    (*env)->DeleteLocalRef(env, driver_name_j);
    if ((*env)->ExceptionCheck(env)) { (*env)->ExceptionClear(env); return NULL; }

    char *result = jstring_to_utf(env, path);
    if (path) (*env)->DeleteLocalRef(env, path);
    return result;
}

// adrenotools_open_libvulkan requires hookLibDir to point at the directory the
// APK's native libraries were extracted to (getApplicationInfo().nativeLibraryDir).
static char *get_native_library_dir(JNIEnv *env, jobject context) {
    if (!context) return NULL;

    jclass context_class = (*env)->GetObjectClass(env, context);
    jmethodID get_app_info = (*env)->GetMethodID(
        env, context_class, "getApplicationInfo", "()Landroid/content/pm/ApplicationInfo;");
    (*env)->DeleteLocalRef(env, context_class);
    if (!get_app_info) { (*env)->ExceptionClear(env); return NULL; }

    jobject app_info = (*env)->CallObjectMethod(env, context, get_app_info);
    if ((*env)->ExceptionCheck(env) || !app_info) { (*env)->ExceptionClear(env); return NULL; }

    jclass app_info_class = (*env)->GetObjectClass(env, app_info);
    jfieldID native_lib_dir_field = (*env)->GetFieldID(
        env, app_info_class, "nativeLibraryDir", "Ljava/lang/String;");
    (*env)->DeleteLocalRef(env, app_info_class);
    if (!native_lib_dir_field) {
        (*env)->ExceptionClear(env);
        (*env)->DeleteLocalRef(env, app_info);
        return NULL;
    }

    jstring native_lib_dir = (jstring)(*env)->GetObjectField(env, app_info, native_lib_dir_field);
    (*env)->DeleteLocalRef(env, app_info);

    char *result = jstring_to_utf(env, native_lib_dir);
    if (native_lib_dir) (*env)->DeleteLocalRef(env, native_lib_dir);
    return result;
}

static void preload_first_existing(const char **candidates) {
    for (int i = 0; candidates[i]; i++) {
        if (dlopen(candidates[i], RTLD_GLOBAL | RTLD_NOW)) return;
    }
}

static void preload_vendor_icd_deps(void) {
    // Keep OEM Vulkan ICD dependencies globally visible before the loader pulls
    // them in, or DXVK can misreport missing VK_KHR_surface.
    const char *jpeg_candidates[] = {
        "/system/lib64/libjpeg.so",
        "/system_ext/lib64/libjpeg.so",
        "libjpeg.so",
        NULL,
    };
    preload_first_existing(jpeg_candidates);

    const char *crypto_candidates[] = {
        "libcrypto.so",
        NULL,
    };
    preload_first_existing(crypto_candidates);
}

void *winlator_open_system_vulkan(void) {
    preload_vendor_icd_deps();
    return dlopen(LIBVULKAN_PATH, RTLD_LOCAL | RTLD_NOW);
}

void *winlator_open_vulkan(JNIEnv *env, jobject context, const char *driver_name) {
    if (!driver_name || strcmp(driver_name, "System") == 0) {
        return winlator_open_system_vulkan();
    }

    preload_vendor_icd_deps();

    char *libvulkan_path = get_libvulkan_path(env, context, driver_name);
    if (!libvulkan_path) {
        LOGW("no libvulkan path for driver '%s'; falling back to system", driver_name);
        return winlator_open_system_vulkan();
    }

    char *native_library_dir = get_native_library_dir(env, context);
    if (!native_library_dir) {
        free(libvulkan_path);
        return winlator_open_system_vulkan();
    }

    // dirname/basename mutate their argument, so work on independent copies.
    char *dir_copy = strdup(libvulkan_path);
    char *name_copy = strdup(libvulkan_path);
    const char *dir_name = dirname(dir_copy);
    const char *base_name = basename(name_copy);

    // customDriverDir must end with '/': adrenotools concatenates it with the
    // driver soname directly.
    char libvulkan_dir[PATH_MAX] = {0};
    strncpy(libvulkan_dir, dir_name, PATH_MAX - 1);
    size_t dir_len = strlen(libvulkan_dir);
    if (dir_len > 0 && libvulkan_dir[dir_len - 1] != '/') {
        strncat(libvulkan_dir, "/", PATH_MAX - dir_len - 1);
    }

    char *tmp_dir = NULL;
    if (asprintf(&tmp_dir, "%stmp", libvulkan_dir) < 0) tmp_dir = NULL;
    if (tmp_dir) mkdir(tmp_dir, S_IRWXU | S_IRWXG);

    void *handle = adrenotools_open_libvulkan(
        RTLD_LOCAL | RTLD_NOW,
        ADRENOTOOLS_DRIVER_CUSTOM,
        tmp_dir,
        native_library_dir,
        libvulkan_dir,
        base_name,
        NULL,
        NULL);

    free(tmp_dir);
    free(dir_copy);
    free(name_copy);
    free(native_library_dir);
    free(libvulkan_path);

    if (!handle) {
        LOGW("adrenotools could not open driver '%s'; falling back to system", driver_name);
        return winlator_open_system_vulkan();
    }
    return handle;
}