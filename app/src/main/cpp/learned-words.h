// SPDX-License-Identifier: LGPL-2.1-or-later
#pragma once

#include <jni.h>
#include <pinyin_public.h>

namespace {
using WordStatus = fcitx::PinyinUserWordResult;
constexpr jint missingPinyin = -1;
constexpr jint wordError = static_cast<jint>(WordStatus::InternalError);

jbyteArray wordBytes(JNIEnv *env, const std::string &value) {
    auto bytes = env->NewByteArray(value.size());
    if (bytes) {
        env->SetByteArrayRegion(bytes, 0, value.size(),
                                reinterpret_cast<const jbyte *>(value.data()));
    }
    return bytes;
}

// Keep local references bounded even for a large user dictionary.
jint copyWords(JNIEnv *env, jobject output, fcitx::AddonInstance *addon) {
    auto list = addon->call<fcitx::IPinyinEngine::listUserWords>();
    if (list.result != WordStatus::Ok) return static_cast<jint>(list.result);
    auto row = env->FindClass("org/fcitx/fcitx5/android/core/LearnedWord");
    if (!row) return wordError;
    auto ctor = env->GetMethodID(row, "<init>", "([B[BF)V");
    if (!ctor) return wordError;
    auto array = env->GetObjectClass(output);
    if (!array) return wordError;
    auto add = env->GetMethodID(array, "add", "(Ljava/lang/Object;)Z");
    if (!add) return wordError;
    for (const auto &entry : list.words) {
        if (env->PushLocalFrame(3) < 0) return wordError;
        auto word = wordBytes(env, entry.word);
        auto reading = word ? wordBytes(env, entry.reading) : nullptr;
        auto item = reading ? env->NewObject(row, ctor, word, reading, entry.cost) : nullptr;
        if (item) env->CallBooleanMethod(output, add, item);
        env->PopLocalFrame(nullptr);
        if (env->ExceptionCheck()) return wordError;
    }
    return static_cast<jint>(list.result);
}

std::string wordText(JNIEnv *env, jbyteArray bytes) {
    std::string text(env->GetArrayLength(bytes), '\0');
    env->GetByteArrayRegion(bytes, 0, text.size(), reinterpret_cast<jbyte *>(text.data()));
    return text;
}
} // namespace
