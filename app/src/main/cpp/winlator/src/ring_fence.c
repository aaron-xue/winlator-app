#include <jni.h>
#include <limits.h>
#include <stdatomic.h>
#include <stdint.h>
#include <linux/futex.h>
#include <sys/syscall.h>
#include <unistd.h>

// Store-store barrier (dmb ish on arm64) so ring event/snapshot payload stores
// are visible before the sequence word that publishes them.
JNIEXPORT void JNICALL
Java_com_winlator_deck_FakeInputWriter_nativeStoreFence(
    JNIEnv *env, jclass clazz) {
  (void)env;
  (void)clazz;
  atomic_thread_fence(memory_order_release);
}

// Wakes any futex waiter on the ring at the given offset. This is a latency
// optimization only and a harmless no-op when no waiter exists.
JNIEXPORT void JNICALL
Java_com_winlator_deck_FakeInputWriter_nativeWake(
    JNIEnv *env, jclass clazz, jobject buffer, jint offset) {
  (void)env;
  (void)clazz;
  uint8_t *base = (*env)->GetDirectBufferAddress(env, buffer);
  if (base) syscall(SYS_futex, base + offset, FUTEX_WAKE, INT_MAX, NULL, NULL, 0);
}