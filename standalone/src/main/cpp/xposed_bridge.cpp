#include <jni.h>
#include <android/log.h>
#include <lsplant.hpp>

#define LOG_TAG "BossAutoZygisk"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern "C" JNIEXPORT jobject JNICALL
Java_de_robv_android_xposed_XposedBridge_hook0(JNIEnv *env, jclass, jobject context,
                                               jobject original, jobject callback) {
    jobject backup = lsplant::Hook(env, original, context, callback);
    if (backup == nullptr) {
        LOGE("lsplant::Hook failed");
    }
    return backup;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_de_robv_android_xposed_XposedBridge_unhook0(JNIEnv *env, jclass, jobject target) {
    return lsplant::UnHook(env, target) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_de_robv_android_xposed_XposedBridge_deoptimize0(JNIEnv *env, jclass, jobject method) {
    return lsplant::Deoptimize(env, method) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_de_robv_android_xposed_XposedBridge_isHooked0(JNIEnv *env, jclass, jobject method) {
    return lsplant::IsHooked(env, method) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_de_robv_android_xposed_XposedBridge_makeClassInheritable0(JNIEnv *env, jclass, jclass clazz) {
    return lsplant::MakeClassInheritable(env, clazz) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jobject JNICALL
Java_de_robv_android_xposed_XposedBridge_allocateInstance0(JNIEnv *env, jclass, jclass clazz) {
    return env->AllocObject(clazz);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_de_robv_android_xposed_XposedBridge_invokeConstructor0(
        JNIEnv *, jclass, jobject, jobject, jobjectArray) {
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_de_robv_android_xposed_XposedBridge_disableProfileSaver(JNIEnv *, jclass) {
    return JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_de_robv_android_xposed_XposedBridge_disableHiddenApiRestrictions(JNIEnv *, jclass) {
    return JNI_FALSE;
}
