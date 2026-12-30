package com.ks.android.minecrft.launcher;

import android.app.NativeActivity;
import android.content.Intent;

/**
 * NativeActivity hosting the Rust + Slint UI.
 *
 * All game import and launch work is delegated to KsHost. This class only
 * bridges Android activity results and resume events back into the Rust side.
 */
public class KsNativeActivity extends NativeActivity {
    static final int REQUEST_PICK_APK = 0x4B53;

    static {
        // Ensure JNI methods exported by libks_mcl.so are visible to the app
        // class loader before NativeActivity starts the Rust event loop.
        System.loadLibrary("ks_mcl");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_APK) {
            KsHost.onApkPickerResult(this, resultCode, data);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        KsHost.notifyResumed();
    }
}
