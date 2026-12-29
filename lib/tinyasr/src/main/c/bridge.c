// SPDX-License-Identifier: LGPL-2.1-or-later
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <tinyasr.h>

static void fail(JNIEnv *env, const char *reason) {
    if ((*env)->ExceptionCheck(env)) return;
    jclass type = (*env)->FindClass(env, "java/lang/IllegalStateException");
    if (type) (*env)->ThrowNew(env, type, reason);
}

JNIEXPORT jlong JNICALL Java_org_fcitx_tinyasr_Native_load(
    JNIEnv *env, jobject self, jbyteArray model, jbyteArray vad, jint threads) {
    (void)self;
    if (tinyasr_version() != 10) {
        fail(env, "Unsupported tinyasr API version");
        return 0;
    }
    char error[512] = {0};
    jsize n = (*env)->GetArrayLength(env, model);
    jsize m = (*env)->GetArrayLength(env, vad);
    jbyte *a = (*env)->GetByteArrayElements(env, model, NULL);
    if (!a) return 0;
    jbyte *b = (*env)->GetByteArrayElements(env, vad, NULL);
    tinyasr_models *models = NULL;
    if (b) {
        models = tinyasr_load((uint8_t *)a, n, (uint8_t *)b, m, error, sizeof error);
        (*env)->ReleaseByteArrayElements(env, vad, b, JNI_ABORT);
    }
    (*env)->ReleaseByteArrayElements(env, model, a, JNI_ABORT);
    if (!models) {
        fail(env, *error ? error : "tinyasr load failed");
        return 0;
    }
    tinyasr_set_threads(models, threads);
    return (jlong)(intptr_t)models;
}

// The next call invalidates the piece. Copy each JSON array into an outer array.
JNIEXPORT jbyteArray JNICALL Java_org_fcitx_tinyasr_Native_transcribe(
    JNIEnv *env, jobject self, jlong handle, jfloatArray pcm) {
    (void)self;
    if (!handle) {
        fail(env, "tinyasr model closed");
        return NULL;
    }
    char error[512] = {0};
    tinyasr_file *file = tinyasr_file_new((tinyasr_models *)(intptr_t)handle,
                                         "zh-Hans", 0, error, sizeof error);
    if (!file) {
        fail(env, *error ? error : "tinyasr file creation failed");
        return NULL;
    }

    jbyteArray result = NULL;
    char *out = NULL;
    jsize n = (*env)->GetArrayLength(env, pcm);
    if (n) {
        jfloat *samples = (*env)->GetFloatArrayElements(env, pcm, NULL);
        if (!samples) goto cleanup;
        tinyasr_file_push(file, samples, n);
        (*env)->ReleaseFloatArrayElements(env, pcm, samples, JNI_ABORT);
    }
    tinyasr_file_finish(file);
    size_t used = 1;
    out = malloc(2);
    if (!out) goto oom;
    out[0] = '[';
    const char *piece;
    while ((piece = tinyasr_file_next(file))) {
        size_t length = strlen(piece);
        if (length > INT32_MAX || used + length + 2 > INT32_MAX) goto oom;
        char *next = realloc(out, used + length + 2);
        if (!next) goto oom;
        out = next;
        if (used > 1) out[used++] = ',';
        memcpy(out + used, piece, length);
        used += length;
    }
    out[used++] = ']';
    result = (*env)->NewByteArray(env, (jsize)used);
    if (result) (*env)->SetByteArrayRegion(env, result, 0, (jsize)used, (jbyte *)out);
    goto cleanup;
oom:
    fail(env, "tinyasr result allocation failed");
cleanup:
    free(out);
    tinyasr_file_free(file);
    return result;
}

JNIEXPORT void JNICALL Java_org_fcitx_tinyasr_Native_free(
    JNIEnv *env, jobject self, jlong handle) {
    (void)env;
    (void)self;
    if (handle) tinyasr_free((tinyasr_models *)(intptr_t)handle);
}
