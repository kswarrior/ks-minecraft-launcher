package com.ks.andriod.mcpe.launcher;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;

/**
 * KS MPL home screen: landscape, full-screen, single real action — load the installed
 * Minecraft Bedrock runtime inside KS MPL's own process and show it here.
 */
public final class MainActivity extends Activity {

    static final String MINECRAFT_PACKAGE = MinecraftRuntimeHost.MINECRAFT_PACKAGE;
    static final String MINECRAFT_MAIN_ACTIVITY = MinecraftRuntimeHost.MINECRAFT_MAIN_ACTIVITY;
    static final String PLAY_STORE_WEB_URI =
            "https://play.google.com/store/apps/details?id=" + MINECRAFT_PACKAGE;
    static final String PLAY_STORE_MARKET_URI =
            "market://details?id=" + MINECRAFT_PACKAGE;

    private View content;
    private View statusDot;
    private TextView statusText;
    private TextView appVersion;
    private Button launchButton;
    private FrameLayout gameContainer;
    private View runtimeLoading;
    private MinecraftRuntimeHost runtimeHost;
    private PackageManager packageManager;
    private int basePaddingLeft;
    private int basePaddingTop;
    private int basePaddingRight;
    private int basePaddingBottom;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureWindow();
        setContentView(R.layout.activity_main);

        packageManager = getPackageManager();
        content = findViewById(R.id.content);
        statusDot = findViewById(R.id.status_dot);
        statusText = findViewById(R.id.status_text);
        appVersion = findViewById(R.id.app_version);
        launchButton = findViewById(R.id.launch_button);
        gameContainer = findViewById(R.id.game_container);
        runtimeLoading = findViewById(R.id.runtime_loading);

        basePaddingLeft = content.getPaddingLeft();
        basePaddingTop = content.getPaddingTop();
        basePaddingRight = content.getPaddingRight();
        basePaddingBottom = content.getPaddingBottom();
        appVersion.setText(getString(R.string.app_version, resolveVersionName()));
        applySafeAreaInsets();
        launchButton.setOnClickListener(view -> launchMinecraft());

        runtimeHost = new MinecraftRuntimeHost(this, gameContainer, new MinecraftRuntimeHost.Listener() {
            @Override
            public void onRuntimeAttached() {
                showGame();
            }

            @Override
            public void onRuntimeFailed(String message) {
                showHome();
                showLaunchFailureDialog(message);
                refreshMinecraftStatus();
            }

            @Override
            public void onRuntimeReturned() {
                showHome();
                refreshMinecraftStatus();
            }
        });

        showHome();
        refreshMinecraftStatus();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (runtimeHost != null) {
            runtimeHost.onHostStart();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
        if (runtimeHost != null) {
            runtimeHost.onHostResume();
        }
        refreshMinecraftStatus();
    }

    @Override
    protected void onPause() {
        if (runtimeHost != null) {
            runtimeHost.onHostPause();
        }
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (runtimeHost != null) {
            runtimeHost.onHostStop();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (runtimeHost != null) {
            runtimeHost.destroy();
        }
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
        if (runtimeHost != null) {
            runtimeHost.onHostWindowFocusChanged(hasFocus);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (runtimeHost != null) {
            runtimeHost.onHostConfigurationChanged(newConfig);
        }
    }

    @Override
    public void onBackPressed() {
        if (runtimeHost != null && runtimeHost.isActive()) {
            runtimeHost.handleBackPressed();
            return;
        }
        if (runtimeHost != null && runtimeHost.isPreparing()) {
            // The user backed out while the runtime was still loading; cancel cleanly.
            runtimeHost.destroy();
            showHome();
            refreshMinecraftStatus();
            return;
        }
        super.onBackPressed();
    }

    @SuppressWarnings("deprecation")
    private void configureWindow() {
        Window window = getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attributes);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            Api30Impl.configure(window);
        } else {
            hideLegacySystemBars();
        }
    }

    private void applySafeAreaInsets() {
        content.setOnApplyWindowInsetsListener((view, insets) -> {
            int[] safe = Build.VERSION.SDK_INT >= 30
                    ? Api30Impl.safeInsets(insets)
                    : legacySafeInsets(insets);
            view.setPadding(
                    basePaddingLeft + safe[0],
                    basePaddingTop + safe[1],
                    basePaddingRight + safe[2],
                    basePaddingBottom + safe[3]);
            return insets;
        });
        content.requestApplyInsets();
    }

    @SuppressWarnings("deprecation")
    private int[] legacySafeInsets(WindowInsets insets) {
        int left = insets.getSystemWindowInsetLeft();
        int top = insets.getSystemWindowInsetTop();
        int right = insets.getSystemWindowInsetRight();
        int bottom = insets.getSystemWindowInsetBottom();
        if (Build.VERSION.SDK_INT >= 28) {
            int[] cutout = Api28Impl.safeCutoutInsets(insets);
            left = Math.max(left, cutout[0]);
            top = Math.max(top, cutout[1]);
            right = Math.max(right, cutout[2]);
            bottom = Math.max(bottom, cutout[3]);
        }
        return new int[]{left, top, right, bottom};
    }

    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            Api30Impl.hide(getWindow());
        } else {
            hideLegacySystemBars();
        }
    }

    @SuppressWarnings("deprecation")
    private void hideLegacySystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void showHome() {
        content.setVisibility(View.VISIBLE);
        gameContainer.setVisibility(View.GONE);
        runtimeLoading.setVisibility(View.GONE);
        launchButton.setEnabled(true);
    }

    private void showLoading() {
        content.setVisibility(View.VISIBLE);
        gameContainer.setVisibility(View.GONE);
        runtimeLoading.setVisibility(View.VISIBLE);
        launchButton.setEnabled(false);
    }

    private void showGame() {
        content.setVisibility(View.GONE);
        runtimeLoading.setVisibility(View.GONE);
        gameContainer.setVisibility(View.VISIBLE);
        launchButton.setEnabled(false);
    }

    private void refreshMinecraftStatus() {
        if (runtimeHost != null && runtimeHost.isActive()) {
            setStatus(R.string.status_running, R.color.ks_accent);
            return;
        }
        if (runtimeHost != null && runtimeHost.isPreparing()) {
            setStatus(R.string.status_loading, R.color.ks_amber);
            return;
        }
        switch (resolveRuntimeAction()) {
            case HOST_IN_PROCESS:
                setStatus(R.string.status_ready, R.color.ks_accent);
                break;
            case MAIN_ACTIVITY_MISSING:
                setStatus(R.string.status_no_launch, R.color.ks_amber);
                break;
            case RUNTIME_UNREADABLE:
                setStatus(R.string.status_unreadable, R.color.ks_amber);
                break;
            case NOT_INSTALLED:
            default:
                setStatus(R.string.status_not_installed, R.color.ks_amber);
                break;
        }
    }

    private void setStatus(int textRes, int colorRes) {
        statusText.setText(textRes);
        Drawable dotBackground = statusDot.getBackground().mutate();
        dotBackground.setTint(getColor(colorRes));
    }

    private void launchMinecraft() {
        if (runtimeHost.isActive() || runtimeHost.isPreparing()) {
            return;
        }
        switch (resolveRuntimeAction()) {
            case HOST_IN_PROCESS:
                showLoading();
                setStatus(R.string.status_loading, R.color.ks_amber);
                runtimeHost.start();
                break;
            case NOT_INSTALLED:
                showNotInstalledDialog();
                break;
            case RUNTIME_UNREADABLE:
                showLaunchFailureDialog(getString(R.string.dialog_message_runtime_unreadable));
                break;
            case MAIN_ACTIVITY_MISSING:
            default:
                showLaunchFailureDialog(getString(R.string.dialog_message_launch_failed));
                break;
        }
        refreshMinecraftStatus();
    }

    private LaunchStrategy.Action resolveRuntimeAction() {
        boolean installed = false;
        boolean mainActivityDeclared = false;
        boolean baseApkReadable = false;
        try {
            ApplicationInfo appInfo = MinecraftRuntimeHost.getApplicationInfo(
                    packageManager, MINECRAFT_PACKAGE);
            installed = true;
            baseApkReadable = appInfo.sourceDir != null && !appInfo.sourceDir.isEmpty()
                    && new File(appInfo.sourceDir).canRead();
        } catch (PackageManager.NameNotFoundException exception) {
            installed = false;
        }
        if (installed) {
            try {
                ActivityInfo activityInfo = MinecraftRuntimeHost.getActivityInfo(
                        packageManager,
                        new ComponentName(MINECRAFT_PACKAGE, MINECRAFT_MAIN_ACTIVITY));
                mainActivityDeclared = activityInfo != null
                        && MINECRAFT_PACKAGE.equals(activityInfo.packageName);
            } catch (PackageManager.NameNotFoundException exception) {
                mainActivityDeclared = false;
            }
        }
        return LaunchStrategy.decide(installed, mainActivityDeclared, baseApkReadable);
    }

    private void showNotInstalledDialog() {
        new AlertDialog.Builder(this, R.style.Theme_KSMpl_Dialog)
                .setTitle(R.string.dialog_title_not_installed)
                .setMessage(R.string.dialog_message_not_installed)
                .setPositiveButton(R.string.action_ok, null)
                .setNegativeButton(R.string.action_open_play_store,
                        (dialog, which) -> openPlayStore())
                .show();
    }

    private void showLaunchFailureDialog(String message) {
        new AlertDialog.Builder(this, R.style.Theme_KSMpl_Dialog)
                .setTitle(R.string.dialog_title_launch_failed)
                .setMessage(message)
                .setPositiveButton(R.string.action_ok, null)
                .show();
    }

    private void openPlayStore() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_MARKET_URI)));
            return;
        } catch (ActivityNotFoundException ignored) {
            // Fall through to the web listing.
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_WEB_URI)));
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, R.string.toast_no_store, Toast.LENGTH_SHORT).show();
        }
    }

    private String resolveVersionName() {
        try {
            PackageInfo info = packageManager.getPackageInfo(getPackageName(), 0);
            if (info.versionName != null && !info.versionName.isEmpty()) {
                return info.versionName;
            }
        } catch (PackageManager.NameNotFoundException ignored) {
            // Fall through to the build default.
        }
        return "1.0.0";
    }

    @TargetApi(28)
    private static final class Api28Impl {
        private Api28Impl() {
        }

        static int[] safeCutoutInsets(WindowInsets insets) {
            android.view.DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout == null) {
                return new int[]{0, 0, 0, 0};
            }
            return new int[]{
                    cutout.getSafeInsetLeft(),
                    cutout.getSafeInsetTop(),
                    cutout.getSafeInsetRight(),
                    cutout.getSafeInsetBottom()
            };
        }
    }

    @TargetApi(30)
    private static final class Api30Impl {
        private Api30Impl() {
        }

        static void configure(Window window) {
            // Force decor installation before requesting the insets controller; before this
            // Android 15's PhoneWindow.getInsetsController() dereferences a null DecorView.
            window.getDecorView();
            window.setDecorFitsSystemWindows(false);
            hide(window);
        }

        static void hide(Window window) {
            WindowInsetsController controller = window.getInsetsController();
            if (controller == null) {
                return;
            }
            controller.setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            controller.hide(WindowInsets.Type.systemBars());
        }

        static int[] safeInsets(WindowInsets insets) {
            Insets safe = insets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[]{safe.left, safe.top, safe.right, safe.bottom};
        }
    }
}