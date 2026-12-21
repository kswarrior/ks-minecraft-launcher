package com.ks.andriod.mcpe.launcher;

import android.annotation.RequiresApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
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
import android.widget.TextView;
import android.widget.Toast;

/**
 * KS MPL home screen: landscape, full-screen, single real action — launch Minecraft Bedrock.
 */
public final class MainActivity extends Activity {

    static final String MINECRAFT_PACKAGE = "com.mojang.minecraftpe";
    static final String MINECRAFT_MAIN_ACTIVITY = "com.mojang.minecraftpe.MainActivity";
    static final String PLAY_STORE_WEB_URI =
            "https://play.google.com/store/apps/details?id=" + MINECRAFT_PACKAGE;
    static final String PLAY_STORE_MARKET_URI =
            "market://details?id=" + MINECRAFT_PACKAGE;

    private View content;
    private View statusDot;
    private TextView statusText;
    private TextView appVersion;
    private Button launchButton;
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

        basePaddingLeft = content.getPaddingLeft();
        basePaddingTop = content.getPaddingTop();
        basePaddingRight = content.getPaddingRight();
        basePaddingBottom = content.getPaddingBottom();
        appVersion.setText(getString(R.string.app_version, resolveVersionName()));
        applySafeAreaInsets();
        launchButton.setOnClickListener(view -> launchMinecraft());
        refreshMinecraftStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
        refreshMinecraftStatus();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemBars();
        }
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

    private void refreshMinecraftStatus() {
        ResolvedLaunch resolved = resolveMinecraftLaunch();
        int dotColor;
        int textRes;
        switch (resolved.action) {
            case LAUNCH_VIA_PACKAGE_INTENT:
            case LAUNCH_VIA_COMPONENT:
                textRes = R.string.status_ready;
                dotColor = getColor(R.color.ks_accent);
                break;
            case NO_LAUNCH_ACTIVITY:
                textRes = R.string.status_no_launch;
                dotColor = getColor(R.color.ks_amber);
                break;
            case NOT_INSTALLED:
            default:
                textRes = R.string.status_not_installed;
                dotColor = getColor(R.color.ks_amber);
                break;
        }
        statusText.setText(textRes);
        Drawable dotBackground = statusDot.getBackground().mutate();
        dotBackground.setTint(dotColor);
    }

    private void launchMinecraft() {
        ResolvedLaunch resolved = resolveMinecraftLaunch();
        if (resolved.intent == null) {
            if (resolved.action == LaunchStrategy.Action.NOT_INSTALLED) {
                showNotInstalledDialog();
            } else {
                showLaunchFailureDialog(getString(R.string.dialog_message_launch_failed));
            }
            refreshMinecraftStatus();
            return;
        }

        Intent launchIntent = new Intent(resolved.intent);
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(launchIntent);
        } catch (ActivityNotFoundException | SecurityException exception) {
            String detail = exception.getMessage();
            String message = (detail == null || detail.trim().isEmpty())
                    ? getString(R.string.dialog_message_launch_failed)
                    : getString(R.string.dialog_message_launch_error, detail);
            showLaunchFailureDialog(message);
            refreshMinecraftStatus();
        }
    }

    private ResolvedLaunch resolveMinecraftLaunch() {
        boolean installed = isMinecraftInstalled();

        Intent packageIntent = packageManager.getLaunchIntentForPackage(MINECRAFT_PACKAGE);
        boolean packageIntentResolves = isExportedMinecraftActivity(packageIntent);

        Intent explicitIntent = new Intent(Intent.ACTION_MAIN);
        explicitIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        explicitIntent.setComponent(new ComponentName(MINECRAFT_PACKAGE, MINECRAFT_MAIN_ACTIVITY));
        boolean explicitIntentResolves = isExportedMinecraftActivity(explicitIntent);

        LaunchStrategy.Action action = LaunchStrategy.decide(
                packageIntentResolves, installed, explicitIntentResolves);
        Intent resolvedIntent;
        switch (action) {
            case LAUNCH_VIA_PACKAGE_INTENT:
                resolvedIntent = packageIntent;
                break;
            case LAUNCH_VIA_COMPONENT:
                resolvedIntent = explicitIntent;
                break;
            case NOT_INSTALLED:
            case NO_LAUNCH_ACTIVITY:
            default:
                resolvedIntent = null;
                break;
        }
        return new ResolvedLaunch(action, resolvedIntent);
    }

    private boolean isExportedMinecraftActivity(Intent intent) {
        if (intent == null) {
            return false;
        }
        ActivityInfo activityInfo = intent.resolveActivityInfo(packageManager, 0);
        return activityInfo != null
                && activityInfo.exported
                && MINECRAFT_PACKAGE.equals(activityInfo.packageName);
    }

    private boolean isMinecraftInstalled() {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                return Api33Impl.isPackageInstalled(packageManager, MINECRAFT_PACKAGE);
            }
            packageManager.getApplicationInfo(MINECRAFT_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException exception) {
            return false;
        }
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

    private static final class ResolvedLaunch {
        final LaunchStrategy.Action action;
        final Intent intent;

        ResolvedLaunch(LaunchStrategy.Action action, Intent intent) {
            this.action = action;
            this.intent = intent;
        }
    }

    @RequiresApi(28)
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

    @RequiresApi(30)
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

    @RequiresApi(33)
    private static final class Api33Impl {
        private Api33Impl() {
        }

        static boolean isPackageInstalled(PackageManager packageManager, String packageName)
                throws PackageManager.NameNotFoundException {
            packageManager.getApplicationInfo(
                    packageName, PackageManager.ApplicationInfoFlags.of(0));
            return true;
        }
    }
}
