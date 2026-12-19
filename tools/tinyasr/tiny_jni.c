#include <jni.h>
#include <time.h>
#include <stdint.h>
#include <string.h>
#include "tinyasr.h"

#define FUN(name) Java_local_pixelboard_asr_Engine_##name
static double monotonic(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec + 1e-9 * t.tv_nsec;
}

JNIEXPORT jlong JNICALL FUN(load)(JNIEnv *env, jclass cls, jstring asr, jstring vad) {
    const char *path = (*env)->GetStringUTFChars(env, asr, NULL);
    if (!path) return 0;
    const char *silero = (*env)->GetStringUTFChars(env, vad, NULL);
    tinyasr_models *models = NULL;
    if (silero) {
        char error[256] = {0};
        models = tinyasr_load_file(path, silero, error, sizeof(error));
        (*env)->ReleaseStringUTFChars(env, vad, silero);
    }
    (*env)->ReleaseStringUTFChars(env, asr, path);
    if (models) tinyasr_set_threads(models, 2);
    return (jlong)(intptr_t)models;
}

JNIEXPORT jlong JNICALL FUN(start)(JNIEnv *env, jclass cls, jlong models, jstring lang) {
    if (!models || !lang) return 0;
    const char *code = (*env)->GetStringUTFChars(env, lang, NULL);
    if (!code) return 0;
    // Unknown codes would otherwise enable an unintended decoder in TinyASR.
    tinyasr_models *m = (tinyasr_models *)(intptr_t)models;
    tinyasr_session *s = NULL;
    for (uint32_t i = 0; i < tinyasr_lang_count(m); ++i) {
        const char *candidate = tinyasr_lang(m, i);
        if (candidate && strcmp(candidate, code) == 0) {
            s = tinyasr_session_new(m, code, code, monotonic, 4, 0);
            break;
        }
    }
    (*env)->ReleaseStringUTFChars(env, lang, code);
    return (jlong)(intptr_t)s;
}

JNIEXPORT jbyteArray JNICALL FUN(read)(JNIEnv *env, jclass cls, jlong handle,
                                     jshortArray input, jint n) {
    tinyasr_session *s = (tinyasr_session *)(intptr_t)handle;
    const char *json;
    if (!input) {
        json = tinyasr_session_finish(s);
    } else {
        if (n <= 0 || n > 1600 || n > (*env)->GetArrayLength(env, input)) return NULL;
        jshort samples[1600];
        float pcm[1600];
        (*env)->GetShortArrayRegion(env, input, 0, n, samples);
        if ((*env)->ExceptionCheck(env)) return NULL;
        for (int i = 0; i < n; ++i) pcm[i] = samples[i] / 32768.0f;
        json = tinyasr_session_push(s, pcm, (size_t)n);
    }
    if (!json) return NULL;
    size_t size = strlen(json);
    if (size > INT32_MAX) return NULL;
    jbyteArray copy = (*env)->NewByteArray(env, (jsize)size);
    if (copy) (*env)->SetByteArrayRegion(env, copy, 0, (jsize)size, (const jbyte *)json);
    return copy;
}

JNIEXPORT void JNICALL FUN(end)(JNIEnv *env, jclass cls, jlong session) {
    tinyasr_session_free((tinyasr_session *)(intptr_t)session);
}
JNIEXPORT void JNICALL FUN(unload)(JNIEnv *env, jclass cls, jlong models) {
    tinyasr_free((tinyasr_models *)(intptr_t)models);
}
