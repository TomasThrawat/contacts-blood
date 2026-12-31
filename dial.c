#include <jni.h>
#include <pthread.h>
#include <stddef.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
/* slot 0: number to dial, slot 1: latest contacts to store */
static uint8_t *slot[2];
static size_t size[2];
static void put(int i, const uint8_t *p, size_t n) {
    uint8_t *copy = malloc(n + 1);
    if (!copy) return;
    if (n) memcpy(copy, p, n);
    pthread_mutex_lock(&lock);
    free(slot[i]);
    slot[i] = copy;
    size[i] = n;
    pthread_mutex_unlock(&lock);
}
void app_dial(const uint8_t *p, size_t n) { put(0, p, n); }
void app_save(const uint8_t *p, size_t n) { put(1, p, n); }
static jbyteArray take(JNIEnv *env, jclass cls, jint i) {
    (void)cls;
    jbyteArray out = NULL;
    pthread_mutex_lock(&lock);
    if (slot[i]) {
        out = (*env)->NewByteArray(env, (jsize)size[i]);
        if (out) (*env)->SetByteArrayRegion(env, out, 0, (jsize)size[i], (const jbyte *)slot[i]);
        free(slot[i]);
        slot[i] = NULL;
    }
    pthread_mutex_unlock(&lock);
    return out;
}
void app_register_natives(uint64_t vm) {
    JavaVM *jvm = (JavaVM *)(uintptr_t)vm;
    JNIEnv *env = NULL;
    if ((*jvm)->GetEnv(jvm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) return;
    jclass cls = (*env)->FindClass(env, "com/example/contactsblood/MainActivity");
    if (!cls) return;
    JNINativeMethod m = {"take", "(I)[B", (void *)take};
    (*env)->RegisterNatives(env, cls, &m, 1);
}
