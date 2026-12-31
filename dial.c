#include <jni.h>
#include <pthread.h>
#include <stddef.h>
#include <stdint.h>
#include <string.h>
static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static char pending[128];
void app_dial(const uint8_t *p, size_t n) {
    if (n >= sizeof pending) return;
    pthread_mutex_lock(&lock);
    memcpy(pending, p, n);
    pending[n] = 0;
    pthread_mutex_unlock(&lock);
}
static jstring take_dial(JNIEnv *env, jclass cls) {
    (void)cls;
    char copy[sizeof pending];
    pthread_mutex_lock(&lock);
    memcpy(copy, pending, sizeof copy);
    pending[0] = 0;
    pthread_mutex_unlock(&lock);
    return copy[0] ? (*env)->NewStringUTF(env, copy) : NULL;
}
void app_register_natives(uint64_t vm) {
    JavaVM *jvm = (JavaVM *)(uintptr_t)vm;
    JNIEnv *env = NULL;
    if ((*jvm)->GetEnv(jvm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) return;
    jclass cls = (*env)->FindClass(env, "com/example/contactsblood/MainActivity");
    if (!cls) return;
    JNINativeMethod m = {"takeDial", "()Ljava/lang/String;", (void *)take_dial};
    (*env)->RegisterNatives(env, cls, &m, 1);
}
