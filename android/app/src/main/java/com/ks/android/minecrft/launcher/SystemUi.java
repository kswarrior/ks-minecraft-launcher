package com.ks.android.minecrft.launcher;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

/** Keeps the launcher and game host in immersive full-screen mode. */
final class SystemUi {
    private SystemUi() {
    }

    @SuppressWarnings("deprecation")
    static void hideSystemBars(Activity activity) {
        try {
            Window window = activity.getWindow();
            if (window == null) {
                return;
            }
            // Match LeviLauncher's BaseActivity.hideSystemUI(): obtain the
            // DecorView first and ask it for the insets controller directly.
            // PhoneWindow.getInsetsController() dereferences mDecor and can
            // throw a NullPointerException before the decor view is attached.
            View decorView = window.getDecorView();
            if (decorView == null) {
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false);
                WindowInsetsController controller = decorView.getWindowInsetsController();
                if (controller != null) {
                    controller.hide(
                            WindowInsets.Type.statusBars()
                                    | WindowInsets.Type.navigationBars());
                    controller.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            } else {
                decorView.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
        } catch (Throwable ignored) {
            // System UI tweaks are cosmetic; never let them break an Activity.
        }
    }
}
