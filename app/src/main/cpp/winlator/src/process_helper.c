#include <jni.h>
#include <sys/syscall.h>
#include <unistd.h>
#include <errno.h>

JNIEXPORT jint JNICALL
Java_com_winlator_core_ProcessHelper_tgkill(JNIEnv *env, jclass clazz, jint tgid, jint tid, jint sig) {
    long result = syscall(__NR_tgkill, tgid, tid, sig);
    return result == 0 ? 0 : -errno;
}