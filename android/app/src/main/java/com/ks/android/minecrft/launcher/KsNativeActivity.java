package com.ks.android.minecrft.launcher;

import android.app.NativeActivity;
import android.content.Intent;
import android.os.Bundle;

/**
 * NativeActivity hosting the Rust + Slint UI.
 *
 * All game import and launch work is delegated to KsHost. This class only
 * bridges Android activity results and resume events back into the Rust side.
 */
public class KsNativeActivity extends NativeActivity {
    static final int REQUEST_PICK_APK = 0x4B53;
    static final int REQUEST_PICK_SKIN = 0x4B55;
    static final int REQUEST_PICK_BACKGROUND = 0x4B56;
    static final int REQUEST_PICK_PACK = 0x4B57;
    static final int REQUEST_PICK_PLUGIN = 0x4B58;
    static final int REQUEST_IMPORT_OPTIONS = 0x4B59;
    static final int REQUEST_EXPORT_OPTIONS = 0x4B5A;

    static {
        // Ensure JNI methods exported by libks_mcl.so are visible to the app
        // class loader before NativeActivity starts the Rust event loop.
        System.loadLibrary("ks_mcl");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SystemUi.hideSystemBars(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        SystemUi.hideSystemBars(this);
        KsHost.notifyResumed();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            SystemUi.hideSystemBars(this);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_APK) {
            KsHost.onApkPickerResult(this, resultCode, data);
        } else if (requestCode == REQUEST_PICK_SKIN) {
            KsHost.onSkinPickerResult(this, resultCode, data);
        } else if (requestCode == REQUEST_PICK_BACKGROUND) {
            KsHost.onBackgroundPickerResult(this, resultCode, data);
        } else if (requestCode == REQUEST_PICK_PACK) {
            KsHost.onPackPickerResult(this, resultCode, data);
        } else if (requestCode == REQUEST_PICK_PLUGIN) {
            KsHost.onPluginPickerResult(this, resultCode, data);
        } else if (requestCode == REQUEST_IMPORT_OPTIONS) {
            KsHost.onOptionsImportResult(this, resultCode, data);
        } else if (requestCode == REQUEST_EXPORT_OPTIONS) {
            KsHost.onOptionsExportResult(this, resultCode, data);
        }
    }

}
