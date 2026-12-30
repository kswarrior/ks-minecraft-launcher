#include <jni.h>

/*
 * Minimal JNI shim for GameActivity's android.app.lib_name metadata.
 *
 * The real GameActivity JNI entry points are exported by the Minecraft
 * libminecraftpe.so that GameHostActivity loads before calling
 * super.onCreate(). This library only needs a valid JNI_OnLoad so that
 * System.loadLibrary("ks_game_host") succeeds.
 */
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void) vm;
    (void) reserved;
    return JNI_VERSION_1_6;
}
