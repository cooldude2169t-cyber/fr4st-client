#include <jni.h>

JNIEXPORT jstring JNICALL
Java_com_fr4st_client_NativeBridge_nativeBuildInfo(JNIEnv* env, jclass) {
    return env->NewStringUTF("Fr4stNative 0.1.0 (Windows x64 JNI)");
}
