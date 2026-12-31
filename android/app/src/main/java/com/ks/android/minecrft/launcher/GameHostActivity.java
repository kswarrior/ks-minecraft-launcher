package com.ks.android.minecrft.launcher;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.mojang.minecraftpe.MainActivity;
import com.microsoft.xal.androidjava.XalInitTelemetry;

import org.conscrypt.Conscrypt;
import org.json.JSONArray;
import org.json.JSONObject;
import org.levimc.launcher.util.NativeBridgeHelper;
import org.levimc.launcher.util.NativeImageGuard;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Security;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Per-version Minecraft host activity.
 *
 * Minecraft's own MainActivity is reused from the vendored compat module. It
 * runs in the main KS MCL process (like LeviLauncher) so helper activities
 * such as Xbox browser authentication share the loaded native runtime. Every
 * storage directory, the AssetManager serving Minecraft's resources, and the
 * native library cache are redirected to the selected imported version before
 * Minecraft's onCreate runs.
 */
public class GameHostActivity extends MainActivity {
    private static final String TAG = "KsGameHost";
    private static final String DEFAULT_FIREBASE_APP_ID =
            "1:486187589451:android:b2331110821fe2304bd2ce";
    private static final String DEFAULT_FIREBASE_PROJECT_ID = "minecraft-bedrock-57580";
    private static final String DEFAULT_FIREBASE_SENDER_ID = "486187589451";

    static final String EXTRA_VERSION_ID = "ks.version_id";
    static final String EXTRA_VERSION_NAME = "ks.version_name";
    static final String EXTRA_VERSION_CODE = "ks.version_code";
    static final String EXTRA_BASE_APK = "ks.base_apk";
    static final String EXTRA_SPLIT_APKS = "ks.split_apks";
    static final String EXTRA_LIB_DIR = "ks.lib_dir";
    static final String EXTRA_FILES_DIR = "ks.files_dir";
    static final String EXTRA_DATA_DIR = "ks.data_dir";
    static final String EXTRA_CACHE_DIR = "ks.cache_dir";
    static final String EXTRA_EXTERNAL_FILES_DIR = "ks.external_files_dir";
    static final String EXTRA_OBB_DIR = "ks.obb_dir";
    static final String EXTRA_STATUS_FILE = "ks.status_file";
    static final String EXTRA_THEME_COLOR = "ks.theme_color";
    static final String EXTRA_MENU_BLUR = "ks.menu_blur";
    static final String EXTRA_MENU_OPACITY = "ks.menu_opacity";
    static final String EXTRA_PLUGIN_FEATURES = "ks.plugin_features";
    static final String EXTRA_PLUGINS = "ks.plugins";
    private static final int DEFAULT_THEME_COLOR = 0xFF006400;
    private static final float DEFAULT_MENU_BLUR = 18f;
    private static final float DEFAULT_MENU_OPACITY = 78f;

    static {
        try {
            System.loadLibrary("ks_game_host");
        } catch (Throwable error) {
            Log.w(TAG, "Unable to load ks_game_host", error);
        }
    }

    private String statusFile;
    private String versionName = "";
    private File gameFilesDir;
    private File gameDataDir;
    private File gameCacheDir;
    private File gameExternalDir;
    private File gameObbDir;
    private AssetManager gameAssets;
    private boolean superEntered;
    private boolean superCreated;
    private boolean runtimeStarted;
    private boolean failed;
    private int overlayAccent = DEFAULT_THEME_COLOR;
    private float overlayMenuBlur = DEFAULT_MENU_BLUR;
    private float overlayMenuOpacity = DEFAULT_MENU_OPACITY;
    private int modeMenuSidebarWidth;
    private SidebarBackdropDrawable modeMenuLeftBackground;
    private SidebarBackdropDrawable modeMenuRightBackground;
    private FrameLayout modeMenuOverlay;
    private View modeMenuScrim;
    private View modeMenuLeft;
    private View modeMenuRight;
    private ImageView modeMenuButton;
    private LinearLayout fullbrightButton;
    private Switch fullbrightSwitch;
    private boolean modeMenuOpen;
    private int menuCaptureToken;
    private boolean fullbrightEnabled;
    private final ArrayList<PluginDef> pluginDefs = new ArrayList<>();
    private final ArrayList<PluginFeatureDef> pluginFeatures = new ArrayList<>();
    private final Map<String, PluginFeatureDef> pluginFeatureById = new HashMap<>();
    private WebView pluginWebView;
    private boolean pluginWebViewReady;
    private final ArrayDeque<String> pendingPluginScripts = new ArrayDeque<>();
    private volatile PluginFeatureDef activeScriptFeature;
    private final Handler pluginHandler = new Handler(Looper.getMainLooper());
    private final Object statusLock = new Object();

    private static final class PluginDef {
        String id = "";
        String name = "";
        String script = "";
        boolean scriptQueued;
    }

    private static final class PluginFeatureDef {
        PluginDef plugin;
        String key = "";
        String id = "";
        String name = "";
        String side = "";
        String type = "button";
        String script = "";
        String onLabel = "";
        String offLabel = "";
        JSONArray actions;
        JSONArray onActions;
        JSONArray offActions;
        boolean toggle;
        boolean active;
        boolean placeholder;
        TextView buttonView;
        TextView labelView;
        Switch switchView;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        final Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            if (failed && error.getClass().getName().endsWith("SuperNotCalledException")) {
                // Failure happened before MainActivity.onCreate ran. The
                // specific error was already published to the launch status
                // file; terminate quietly instead of showing a crash dialog.
                Log.w(TAG, "Aborting game process after pre-super failure");
                android.os.Process.killProcess(android.os.Process.myPid());
                return;
            }
            if (thread == android.os.Looper.getMainLooper().getThread()
                    && !failed && statusFile != null) {
                writeStatus("error", "Minecraft crashed: " + safeMessage(error), 0);
            }
            if (previousHandler != null) {
                previousHandler.uncaughtException(thread, error);
            } else {
                android.os.Process.killProcess(android.os.Process.myPid());
            }
        });
        android.content.Intent launchIntent = getIntent();
        statusFile = launchIntent != null ? launchIntent.getStringExtra(EXTRA_STATUS_FILE) : null;
        versionName = launchIntent != null && launchIntent.getStringExtra(EXTRA_VERSION_NAME) != null
                ? launchIntent.getStringExtra(EXTRA_VERSION_NAME)
                : "";
        if (launchIntent != null) {
            overlayAccent = launchIntent.getIntExtra(EXTRA_THEME_COLOR, DEFAULT_THEME_COLOR);
            overlayMenuBlur = Math.max(0f, Math.min(40f,
                    launchIntent.getFloatExtra(EXTRA_MENU_BLUR, DEFAULT_MENU_BLUR)));
            overlayMenuOpacity = Math.max(20f, Math.min(100f,
                    launchIntent.getFloatExtra(EXTRA_MENU_OPACITY, DEFAULT_MENU_OPACITY)));
            parsePluginsFromIntent(launchIntent);
        }
        if (savedInstanceState != null) {
            // Match LeviLauncher: never restore a second native Minecraft
            // runtime on top of an existing one. Finish the recreated host.
            Log.i(TAG, "Finishing restored GameHostActivity instance version=" + versionName);
            try {
                superEntered = true;
                super.onCreate(null);
                runtimeStarted = true;
            } catch (Throwable error) {
                Log.e(TAG, "Restored MainActivity.onCreate failed", error);
            } finally {
                finish();
            }
            return;
        }
        Log.i(TAG, "GameHostActivity.onCreate version=" + versionName
                + " process=" + android.app.Application.getProcessName());
        writeStatus("launching", "Preparing game files...", 5);
        try {
            if (launchIntent == null) {
                throw new IOException("Missing launch intent");
            }
            String baseApkPath = launchIntent.getStringExtra(EXTRA_BASE_APK);
            String libDirPath = launchIntent.getStringExtra(EXTRA_LIB_DIR);
            if (baseApkPath == null || libDirPath == null) {
                throw new IOException("Incomplete Minecraft launch configuration");
            }
            File baseApk = new File(baseApkPath);
            if (!baseApk.isFile()) {
                throw new IOException("Minecraft base APK not found: " + baseApkPath);
            }
            gameFilesDir = requireDir(launchIntent.getStringExtra(EXTRA_FILES_DIR), "game files");
            gameDataDir = requireDir(launchIntent.getStringExtra(EXTRA_DATA_DIR), "game data");
            gameCacheDir = requireDir(launchIntent.getStringExtra(EXTRA_CACHE_DIR), "game cache");
            gameExternalDir = requireDir(
                    launchIntent.getStringExtra(EXTRA_EXTERNAL_FILES_DIR), "external files");
            gameObbDir = requireDir(launchIntent.getStringExtra(EXTRA_OBB_DIR), "obb");
            ArrayList<String> splitApks = launchIntent.getStringArrayListExtra(EXTRA_SPLIT_APKS);

            writeStatus("launching", "Loading game resources...", 15);
            gameAssets = createGameAssets(baseApk, splitApks);
            installSecurityProvider();
            configureMinecraftFirebase();

            loadMinecraftLibraries(new File(libDirPath), versionName);

            writeStatus("launching", "Starting Minecraft...", 78);
            Log.i(TAG, "Calling MainActivity.onCreate");
            superEntered = true;
            super.onCreate(savedInstanceState);
            superCreated = true;
            runtimeStarted = true;
            Log.i(TAG, "MainActivity.onCreate returned; Minecraft runtime started");
            try {
                attachModeMenuOverlay();
            } catch (Throwable error) {
                Log.w(TAG, "Unable to attach mode menu overlay", error);
            }
            writeStatus("running", "Minecraft is running", 100);
        } catch (Throwable error) {
            failed = true;
            Log.e(TAG, "Failed to start Minecraft", error);
            writeStatus("error", describeFailure(error, versionName), 0);
            finish();
        }
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()));
    }

    private Drawable roundedBackground(int fillColor, int radiusPx,
            int strokeColor, int strokeWidthPx) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(fillColor);
        shape.setCornerRadius(radiusPx);
        if (strokeWidthPx > 0) {
            shape.setStroke(strokeWidthPx, strokeColor);
        }
        return shape;
    }

    private Drawable pressableBackground(int fillColor, int radiusPx,
            int strokeColor, int strokeWidthPx) {
        Drawable content = roundedBackground(fillColor, radiusPx, strokeColor, strokeWidthPx);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, null);
    }

    private int menuOverlayColor() {
        int alpha = Math.round(overlayMenuOpacity * 255f / 100f);
        alpha = Math.max(0, Math.min(255, alpha));
        return (alpha << 24) | 0x0015181D;
    }

    private TextView menuFeatureButton(String label) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextColor(0xFFF2F4F7);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setBackground(pressableBackground(
                0xFF242A32, dp(10), 0x40FFFFFF, dp(1)));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(v -> Toast.makeText(
                GameHostActivity.this,
                label + " - coming soon",
                Toast.LENGTH_SHORT).show());
        return button;
    }

    private LinearLayout menuFullbrightToggle() {
        int accent = overlayAccent | 0xFF000000;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(8), 0);
        row.setBackground(pressableBackground(
                0xFF242A32, dp(10), 0, 0));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription("Fullbright");

        TextView label = new TextView(this);
        label.setText("Fullbright");
        label.setTextColor(0xFFF2F4F7);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch toggle = new Switch(this);
        toggle.setShowText(false);
        toggle.setChecked(false);
        toggle.setClickable(false);
        toggle.setFocusable(false);
        toggle.setThumbTintList(new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {0xFFFFFFFF, 0xFFB0B7C3}));
        toggle.setTrackTintList(new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {accent, 0xFF3A424E}));
        row.addView(toggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        fullbrightSwitch = toggle;
        return row;
    }

    private void attachModeMenuOverlay() {
        if (modeMenuOverlay != null) {
            return;
        }
        final int accent = overlayAccent | 0xFF000000;

        FrameLayout root = new FrameLayout(this);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackgroundColor(0x99000000);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> setModeMenuOpen(false));
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int sidebarWidth = Math.round(
                Math.min(dp(210), Math.max(dp(150), screenWidth * 30 / 100)) * 1.75f);
        modeMenuSidebarWidth = sidebarWidth;

        modeMenuLeftBackground = new SidebarBackdropDrawable(true, dp(18), menuOverlayColor());
        modeMenuRightBackground = new SidebarBackdropDrawable(false, dp(18), menuOverlayColor());

        LinearLayout leftSidebar = new LinearLayout(this);
        leftSidebar.setOrientation(LinearLayout.VERTICAL);
        leftSidebar.setGravity(Gravity.CENTER_VERTICAL);
        leftSidebar.setPadding(dp(14), dp(14), dp(12), dp(14));
        leftSidebar.setBackground(modeMenuLeftBackground);
        leftSidebar.setElevation(dp(12));
        leftSidebar.setClickable(true);
        leftSidebar.setVisibility(View.GONE);

        LinearLayout rightSidebar = new LinearLayout(this);
        rightSidebar.setOrientation(LinearLayout.VERTICAL);
        rightSidebar.setGravity(Gravity.CENTER_VERTICAL);
        rightSidebar.setPadding(dp(12), dp(14), dp(14), dp(14));
        rightSidebar.setBackground(modeMenuRightBackground);
        rightSidebar.setElevation(dp(12));
        rightSidebar.setClickable(true);
        rightSidebar.setVisibility(View.GONE);

        ArrayList<String> leftFeatures = new ArrayList<>();
        ArrayList<String> rightFeatures = new ArrayList<>(Arrays.asList(
                "Fullbright"));
        for (int i = 0; i < pluginFeatures.size(); i++) {
            if ((i & 1) == 0) {
                leftFeatures.add(pluginFeatures.get(i));
            } else {
                rightFeatures.add(pluginFeatures.get(i));
            }
        }

        LinearLayout leftList = new LinearLayout(this);
        leftList.setOrientation(LinearLayout.VERTICAL);
        leftList.setGravity(Gravity.CENTER_VERTICAL);
        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setFillViewport(true);
        leftScroll.setVerticalScrollBarEnabled(false);
        leftScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        leftScroll.addView(leftList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftSidebar.addView(leftScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout rightList = new LinearLayout(this);
        rightList.setOrientation(LinearLayout.VERTICAL);
        rightList.setGravity(Gravity.CENTER_VERTICAL);
        ScrollView rightScroll = new ScrollView(this);
        rightScroll.setFillViewport(true);
        rightScroll.setVerticalScrollBarEnabled(false);
        rightScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rightScroll.addView(rightList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rightSidebar.addView(rightScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        for (int i = 0; i < leftFeatures.size(); i++) {
            TextView feature = menuFeatureButton(leftFeatures.get(i));
            LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            if (i > 0) {
                featureParams.topMargin = dp(9);
            }
            leftList.addView(feature, featureParams);
        }
        for (int i = 0; i < rightFeatures.size(); i++) {
            LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            if (i > 0) {
                featureParams.topMargin = dp(9);
            }
            if (i == 0) {
                fullbrightButton = menuFullbrightToggle();
                fullbrightButton.setOnClickListener(v -> toggleFullbright());
                rightList.addView(fullbrightButton, featureParams);
                continue;
            }
            TextView feature = menuFeatureButton(rightFeatures.get(i));
            rightList.addView(feature, featureParams);
        }

        FrameLayout.LayoutParams leftParams = new FrameLayout.LayoutParams(
                sidebarWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        leftParams.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        leftParams.leftMargin = dp(8);
        leftParams.topMargin = dp(10);
        leftParams.bottomMargin = dp(10);
        root.addView(leftSidebar, leftParams);

        FrameLayout.LayoutParams rightParams = new FrameLayout.LayoutParams(
                sidebarWidth, ViewGroup.LayoutParams.MATCH_PARENT);
        rightParams.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        rightParams.rightMargin = dp(8);
        rightParams.topMargin = dp(10);
        rightParams.bottomMargin = dp(10);
        root.addView(rightSidebar, rightParams);

        final int buttonSize = dp(48);
        Bitmap logo = BitmapFactory.decodeResource(getResources(), R.mipmap.ic_launcher);
        ImageView button = new ImageView(this);
        button.setImageDrawable(new OctagonLogoDrawable(logo));
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setElevation(dp(8));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription("Mode Menu");
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        FrameLayout.LayoutParams buttonParams = new FrameLayout.LayoutParams(
                buttonSize, buttonSize);
        buttonParams.gravity = Gravity.TOP | Gravity.START;
        buttonParams.leftMargin = dp(12);
        buttonParams.topMargin = Math.max(dp(12), (screenHeight - buttonSize) / 2);
        final float touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        button.setOnTouchListener(new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private int startLeft;
            private int startTop;
            private boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                FrameLayout.LayoutParams params =
                        (FrameLayout.LayoutParams) view.getLayoutParams();
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startLeft = params.leftMargin;
                        startTop = params.topMargin;
                        moved = false;
                        view.setPressed(true);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!moved && Math.hypot(dx, dy) > touchSlop) {
                            moved = true;
                        }
                        if (moved) {
                            int maxLeft = Math.max(0, root.getWidth() - view.getWidth());
                            int maxTop = Math.max(0, root.getHeight() - view.getHeight());
                            params.leftMargin = Math.max(0, Math.min(maxLeft, startLeft + Math.round(dx)));
                            params.topMargin = Math.max(0, Math.min(maxTop, startTop + Math.round(dy)));
                            view.setLayoutParams(params);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        view.setPressed(false);
                        if (!moved) {
                            view.performClick();
                            setModeMenuOpen(!modeMenuOpen);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        view.setPressed(false);
                        return true;
                    default:
                        return false;
                }
            }
        });
        root.addView(button, buttonParams);

        modeMenuOverlay = root;
        modeMenuScrim = scrim;
        modeMenuLeft = leftSidebar;
        modeMenuRight = rightSidebar;
        modeMenuButton = button;
        addContentView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private native int nativeSetFullbright(boolean enabled);

    private void updateFullbrightButton() {
        if (fullbrightButton == null) {
            return;
        }
        if (fullbrightSwitch != null) {
            fullbrightSwitch.setChecked(fullbrightEnabled);
        }
        if (fullbrightEnabled) {
            fullbrightButton.setBackground(pressableBackground(
                    overlayAccent | 0xFF000000, dp(10), 0, 0));
        } else {
            fullbrightButton.setBackground(pressableBackground(
                    0xFF242A32, dp(10), 0, 0));
        }
    }

    private void toggleFullbright() {
        boolean next = !fullbrightEnabled;
        int hooks;
        try {
            hooks = nativeSetFullbright(next);
        } catch (Throwable error) {
            Log.w(TAG, "Fullbright toggle failed", error);
            hooks = 0;
        }
        if (next && hooks <= 0) {
            fullbrightEnabled = false;
            updateFullbrightButton();
            Toast.makeText(this,
                    "Fullbright is not supported for this version",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        fullbrightEnabled = next && hooks > 0;
        updateFullbrightButton();
        Toast.makeText(this,
                fullbrightEnabled ? "Fullbright enabled" : "Fullbright disabled",
                Toast.LENGTH_SHORT).show();
    }

    private void setModeMenuOpen(boolean open) {
        modeMenuOpen = open;
        final int token = ++menuCaptureToken;
        if (modeMenuButton != null) {
            modeMenuButton.setAlpha(open ? 0.82f : 1f);
        }
        final View scrim = modeMenuScrim;
        final View left = modeMenuLeft;
        final View right = modeMenuRight;
        if (scrim == null || left == null || right == null) {
            return;
        }
        scrim.animate().cancel();
        left.animate().cancel();
        right.animate().cancel();
        if (open) {
            scrim.setVisibility(View.GONE);
            left.setVisibility(View.GONE);
            right.setVisibility(View.GONE);
            Runnable start = () -> {
                if (modeMenuOpen && token == menuCaptureToken) {
                    animateMenuOpen(scrim, left, right);
                }
            };
            if (overlayMenuBlur > 0f) {
                captureMenuBackdrop(start);
            } else {
                clearMenuBackdrop();
                start.run();
            }
        } else {
            animateMenuClose(scrim, left, right);
        }
    }

    private void animateMenuOpen(View scrim, View left, View right) {
        int slide = Math.max(dp(420), Math.max(left.getWidth(), right.getWidth()));
        scrim.setVisibility(View.VISIBLE);
        scrim.setAlpha(0f);
        scrim.animate()
                .alpha(1f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .start();
        left.setVisibility(View.VISIBLE);
        right.setVisibility(View.VISIBLE);
        left.setTranslationX(-slide);
        right.setTranslationX(slide);
        left.setAlpha(0f);
        right.setAlpha(0f);
        left.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(280)
                .setInterpolator(new OvershootInterpolator(0.9f))
                .start();
        right.animate()
                .translationX(0f)
                .alpha(1f)
                .setDuration(280)
                .setInterpolator(new OvershootInterpolator(0.9f))
                .start();
    }

    private void animateMenuClose(View scrim, View left, View right) {
        int slide = Math.max(dp(420), Math.max(left.getWidth(), right.getWidth()));
        scrim.animate()
                .alpha(0f)
                .setDuration(180)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!modeMenuOpen) {
                        scrim.setVisibility(View.GONE);
                    }
                })
                .start();
        left.animate()
                .translationX(-slide)
                .alpha(0f)
                .setDuration(220)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!modeMenuOpen) {
                        left.setVisibility(View.GONE);
                    }
                })
                .start();
        right.animate()
                .translationX(slide)
                .alpha(0f)
                .setDuration(220)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (!modeMenuOpen) {
                        right.setVisibility(View.GONE);
                    }
                })
                .start();
    }

    private void clearMenuBackdrop() {
        if (modeMenuLeftBackground != null) {
            modeMenuLeftBackground.setBackdrop(null, 0f, 0f, 1f, 1f);
        }
        if (modeMenuRightBackground != null) {
            modeMenuRightBackground.setBackdrop(null, 0f, 0f, 1f, 1f);
        }
    }

    private void captureMenuBackdrop(Runnable onReady) {
        final Window window = getWindow();
        final FrameLayout overlay = modeMenuOverlay;
        if (window == null || overlay == null) {
            onReady.run();
            return;
        }
        int rootWidth = overlay.getWidth();
        int rootHeight = overlay.getHeight();
        if (rootWidth <= 0 || rootHeight <= 0) {
            rootWidth = getResources().getDisplayMetrics().widthPixels;
            rootHeight = getResources().getDisplayMetrics().heightPixels;
        }
        final int bitmapWidth = Math.max(1, rootWidth / 4);
        final int bitmapHeight = Math.max(1, rootHeight / 4);
        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] proceeded = {false};
        final Runnable safeReady = () -> {
            if (!proceeded[0]) {
                proceeded[0] = true;
                onReady.run();
            }
        };
        handler.postDelayed(safeReady, 220);
        try {
            final Bitmap source = Bitmap.createBitmap(
                    bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888);
            PixelCopy.request(window, source, result -> {
                if (result != PixelCopy.SUCCESS) {
                    handler.post(safeReady);
                    return;
                }
                final float density = getResources().getDisplayMetrics().density;
                final float radius = overlayMenuBlur * density / 4f;
                new Thread(() -> {
                    final Bitmap blurred = blurBitmap(source, radius);
                    handler.post(() -> {
                        if (modeMenuOpen && !isFinishing() && !isDestroyed()) {
                            applyMenuBackdrop(blurred);
                        }
                        safeReady.run();
                    });
                }, "KsMenuBlur").start();
            }, handler);
        } catch (Throwable error) {
            Log.w(TAG, "Mode menu backdrop capture failed", error);
            handler.post(safeReady);
        }
    }

    private void applyMenuBackdrop(Bitmap blurred) {
        if (blurred == null || modeMenuOverlay == null
                || modeMenuLeftBackground == null || modeMenuRightBackground == null) {
            return;
        }
        int rootWidth = modeMenuOverlay.getWidth();
        int rootHeight = modeMenuOverlay.getHeight();
        if (rootWidth <= 0 || rootHeight <= 0) {
            rootWidth = getResources().getDisplayMetrics().widthPixels;
            rootHeight = getResources().getDisplayMetrics().heightPixels;
        }
        float top = dp(10);
        float bottom = Math.max(top + 1f, rootHeight - dp(10));
        float leftX = dp(8);
        float rightX = Math.max(leftX, rootWidth - dp(8) - modeMenuSidebarWidth);
        float width = modeMenuSidebarWidth;
        float topFrac = top / rootHeight;
        float heightFrac = (bottom - top) / rootHeight;
        float leftFrac = leftX / rootWidth;
        float leftWidthFrac = width / rootWidth;
        float rightFrac = rightX / rootWidth;
        modeMenuLeftBackground.setBackdrop(
                blurred, leftFrac, topFrac, leftWidthFrac, heightFrac);
        modeMenuRightBackground.setBackdrop(
                blurred, rightFrac, topFrac, leftWidthFrac, heightFrac);
    }

    private static Bitmap blurBitmap(Bitmap source, float radiusFloat) {
        int radius = Math.max(0, Math.round(radiusFloat));
        if (radius == 0) {
            return source;
        }
        int width = source.getWidth();
        int height = source.getHeight();
        int[] pixels = new int[width * height];
        source.getPixels(pixels, 0, width, 0, 0, width, height);
        int[] temp = new int[pixels.length];
        for (int pass = 0; pass < 3; pass++) {
            boxBlurHorizontal(pixels, temp, width, height, radius);
            boxBlurVertical(temp, pixels, width, height, radius);
        }
        Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        result.setPixels(pixels, 0, width, 0, 0, width, height);
        source.recycle();
        return result;
    }

    private static void boxBlurHorizontal(int[] src, int[] dst, int width, int height, int radius) {
        int r = Math.min(radius, Math.max(0, width - 1));
        int diameter = r * 2 + 1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            int a = 0, rr = 0, gg = 0, bb = 0;
            for (int i = -r; i <= r; i++) {
                int px = src[row + Math.max(0, Math.min(width - 1, i))];
                a += (px >>> 24) & 0xff;
                rr += (px >>> 16) & 0xff;
                gg += (px >>> 8) & 0xff;
                bb += px & 0xff;
            }
            for (int x = 0; x < width; x++) {
                dst[row + x] = ((a / diameter) << 24)
                        | ((rr / diameter) << 16)
                        | ((gg / diameter) << 8)
                        | (bb / diameter);
                int removeIndex = Math.max(0, Math.min(width - 1, x - r));
                int addIndex = Math.max(0, Math.min(width - 1, x + r + 1));
                int remove = src[row + removeIndex];
                int add = src[row + addIndex];
                a += ((add >>> 24) & 0xff) - ((remove >>> 24) & 0xff);
                rr += ((add >>> 16) & 0xff) - ((remove >>> 16) & 0xff);
                gg += ((add >>> 8) & 0xff) - ((remove >>> 8) & 0xff);
                bb += (add & 0xff) - (remove & 0xff);
            }
        }
    }

    private static void boxBlurVertical(int[] src, int[] dst, int width, int height, int radius) {
        int r = Math.min(radius, Math.max(0, height - 1));
        int diameter = r * 2 + 1;
        for (int x = 0; x < width; x++) {
            int a = 0, rr = 0, gg = 0, bb = 0;
            for (int i = -r; i <= r; i++) {
                int px = src[Math.max(0, Math.min(height - 1, i)) * width + x];
                a += (px >>> 24) & 0xff;
                rr += (px >>> 16) & 0xff;
                gg += (px >>> 8) & 0xff;
                bb += px & 0xff;
            }
            for (int y = 0; y < height; y++) {
                dst[y * width + x] = ((a / diameter) << 24)
                        | ((rr / diameter) << 16)
                        | ((gg / diameter) << 8)
                        | (bb / diameter);
                int removeIndex = Math.max(0, Math.min(height - 1, y - r));
                int addIndex = Math.max(0, Math.min(height - 1, y + r + 1));
                int remove = src[removeIndex * width + x];
                int add = src[addIndex * width + x];
                a += ((add >>> 24) & 0xff) - ((remove >>> 24) & 0xff);
                rr += ((add >>> 16) & 0xff) - ((remove >>> 16) & 0xff);
                gg += ((add >>> 8) & 0xff) - ((remove >>> 8) & 0xff);
                bb += (add & 0xff) - (remove & 0xff);
            }
        }
    }

    private static final class SidebarBackdropDrawable extends Drawable {
        private final boolean leftSide;
        private final float cornerRadius;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Path clipPath = new Path();
        private final Matrix shaderMatrix = new Matrix();
        private final RectF drawRect = new RectF();
        private Bitmap backdrop;
        private BitmapShader shader;
        private float srcLeft;
        private float srcTop;
        private float srcWidth = 1f;
        private float srcHeight = 1f;

        SidebarBackdropDrawable(boolean leftSide, float cornerRadius, int fillColor) {
            this.leftSide = leftSide;
            this.cornerRadius = cornerRadius;
            fillPaint.setColor(fillColor);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        void setBackdrop(Bitmap bitmap, float left, float top, float width, float height) {
            backdrop = bitmap;
            srcLeft = left;
            srcTop = top;
            srcWidth = Math.max(0.0001f, width);
            srcHeight = Math.max(0.0001f, height);
            if (bitmap != null) {
                shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                bitmapPaint.setShader(shader);
            } else {
                shader = null;
                bitmapPaint.setShader(null);
            }
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            drawRect.set(getBounds());
            clipPath.reset();
            float r = cornerRadius;
            float[] radii = leftSide
                    ? new float[] {0, 0, r, r, r, r, 0, 0}
                    : new float[] {r, r, 0, 0, 0, 0, r, r};
            clipPath.addRoundRect(drawRect, radii, Path.Direction.CW);
            int save = canvas.save();
            canvas.clipPath(clipPath);
            if (backdrop != null && shader != null
                    && backdrop.getWidth() > 0 && backdrop.getHeight() > 0) {
                float bw = backdrop.getWidth();
                float bh = backdrop.getHeight();
                float sourceLeft = srcLeft * bw;
                float sourceTop = srcTop * bh;
                float sourceW = srcWidth * bw;
                float sourceH = srcHeight * bh;
                float scaleX = drawRect.width() / sourceW;
                float scaleY = drawRect.height() / sourceH;
                shaderMatrix.reset();
                shaderMatrix.setScale(scaleX, scaleY);
                shaderMatrix.postTranslate(
                        drawRect.left - sourceLeft * scaleX,
                        drawRect.top - sourceTop * scaleY);
                shader.setLocalMatrix(shaderMatrix);
                canvas.drawRect(drawRect, bitmapPaint);
            }
            canvas.drawRect(drawRect, fillPaint);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static final class OctagonLogoDrawable extends Drawable {
        private final Bitmap bitmap;
        private final Paint logoPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path octagon = new Path();

        OctagonLogoDrawable(Bitmap bitmap) {
            this.bitmap = bitmap;
            logoPaint.setShader(new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setColor(0xCCFFFFFF);
            borderPaint.setStrokeWidth(2f);
        }

        @Override
        protected void onBoundsChange(android.graphics.Rect bounds) {
            super.onBoundsChange(bounds);
            float w = bounds.width();
            float h = bounds.height();
            float cx = bounds.left + w / 2f;
            float cy = bounds.top + h / 2f;
            float radius = Math.min(w, h) / 2f - 1.5f;
            octagon.reset();
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI / 8.0 + i * Math.PI / 4.0;
                float x = cx + (float) Math.cos(angle) * radius;
                float y = cy + (float) Math.sin(angle) * radius;
                if (i == 0) {
                    octagon.moveTo(x, y);
                } else {
                    octagon.lineTo(x, y);
                }
            }
            octagon.close();
            if (bitmap != null && bitmap.getWidth() > 0 && bitmap.getHeight() > 0) {
                float scale = Math.max(
                        bounds.width() / (float) bitmap.getWidth(),
                        bounds.height() / (float) bitmap.getHeight());
                float tx = bounds.left + (bounds.width() - bitmap.getWidth() * scale) / 2f;
                float ty = bounds.top + (bounds.height() - bitmap.getHeight() * scale) / 2f;
                Matrix matrix = new Matrix();
                matrix.setScale(scale, scale);
                matrix.postTranslate(tx, ty);
                logoPaint.getShader().setLocalMatrix(matrix);
            }
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect bounds = getBounds();
            int save = canvas.save();
            canvas.clipPath(octagon);
            canvas.drawRect(bounds, logoPaint);
            canvas.restoreToCount(save);
            canvas.drawPath(octagon, borderPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            logoPaint.setAlpha(alpha);
            borderPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            logoPaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private void installSecurityProvider() {
        try {
            Security.insertProviderAt(Conscrypt.newProvider(), 1);
            Log.i(TAG, "Installed Conscrypt security provider");
        } catch (Throwable error) {
            Log.w(TAG, "Conscrypt provider setup failed", error);
        }
    }

    private void configureMinecraftFirebase() {
        Intent intent = getIntent();
        if (intent == null) {
            return;
        }
        try {
            Resources gameResources = new Resources(
                    gameAssets,
                    getResources().getDisplayMetrics(),
                    getResources().getConfiguration());
            String appId = gameStringResource(gameResources, "google_app_id");
            if (appId.isEmpty()) {
                appId = DEFAULT_FIREBASE_APP_ID;
            }
            String apiKey = gameStringResource(gameResources, "google_api_key");
            if (apiKey.isEmpty()) {
                apiKey = gameStringResource(gameResources, "google_crash_reporting_api_key");
            }
            String projectId = gameStringResource(gameResources, "project_id");
            if (projectId.isEmpty()) {
                projectId = DEFAULT_FIREBASE_PROJECT_ID;
            }
            String senderId = gameStringResource(gameResources, "gcm_defaultSenderId");
            if (senderId.isEmpty()) {
                senderId = DEFAULT_FIREBASE_SENDER_ID;
            }
            intent.putExtra("MINECRAFT_FIREBASE_APP_ID", appId);
            intent.putExtra("MINECRAFT_FIREBASE_API_KEY", apiKey);
            intent.putExtra("MINECRAFT_FIREBASE_PROJECT_ID", projectId);
            intent.putExtra("MINECRAFT_FIREBASE_SENDER_ID", senderId);
            Log.i(TAG, "Configured Minecraft Firebase extras");
        } catch (Throwable error) {
            Log.w(TAG, "Unable to configure Minecraft Firebase extras", error);
        }
    }

    private static String gameStringResource(Resources resources, String name) {
        try {
            int id = resources.getIdentifier(name, "string", KsHost.MC_PACKAGE_NAME);
            if (id == 0) {
                return "";
            }
            String value = resources.getString(id);
            return value == null ? "" : value.trim();
        } catch (Throwable error) {
            return "";
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (superCreated) {
                try {
                    super.onDestroy();
                } catch (Throwable error) {
                    Log.e(TAG, "Minecraft onDestroy failed", error);
                }
            } else if (superEntered) {
                try {
                    super.onDestroy();
                } catch (Throwable ignored) {
                }
            }
        } finally {
            if (!failed && statusFile != null) {
                if (runtimeStarted) {
                    writeStatus("closed", "Minecraft closed", 100);
                } else {
                    writeStatus("error", "Minecraft closed before it finished starting", 0);
                }
            }
        }
    }

    @Override
    public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Log.i(TAG, "GameHostActivity.onNewIntent");
    }

    @Override
    protected void onResume() {
        super.onResume();
        SystemUi.hideSystemBars(this);
        Log.i(TAG, "GameHostActivity.onResume");
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            SystemUi.hideSystemBars(this);
        }
    }

    @Override
    public void onPause() {
        Log.i(TAG, "GameHostActivity.onPause");
        super.onPause();
    }

    @Override
    public AssetManager getAssets() {
        return gameAssets != null ? gameAssets : super.getAssets();
    }

    @Override
    public File getFilesDir() {
        return gameFilesDir != null ? gameFilesDir : super.getFilesDir();
    }

    @Override
    public File getDataDir() {
        return gameDataDir != null ? gameDataDir : super.getDataDir();
    }

    @Override
    public File getCacheDir() {
        return gameCacheDir != null ? gameCacheDir : super.getCacheDir();
    }

    @Override
    public File getExternalFilesDir(String type) {
        if (gameExternalDir == null) {
            return super.getExternalFilesDir(type);
        }
        if (type == null || type.isEmpty()) {
            return gameExternalDir;
        }
        File dir = new File(gameExternalDir, type);
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public File[] getExternalFilesDirs(String type) {
        if (gameExternalDir == null) {
            return super.getExternalFilesDirs(type);
        }
        return new File[] { getExternalFilesDir(type) };
    }

    @Override
    public File getExternalCacheDir() {
        if (gameExternalDir == null) {
            return super.getExternalCacheDir();
        }
        File dir = new File(gameExternalDir, "cache");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public File getObbDir() {
        return gameObbDir != null ? gameObbDir : super.getObbDir();
    }

    @Override
    public File getCodeCacheDir() {
        if (gameCacheDir == null) {
            return super.getCodeCacheDir();
        }
        File dir = new File(gameCacheDir, "code_cache");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public File getNoBackupFilesDir() {
        if (gameFilesDir == null) {
            return super.getNoBackupFilesDir();
        }
        File dir = new File(gameFilesDir, "no_backup");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public File getDatabasePath(String name) {
        if (gameDataDir == null) {
            return super.getDatabasePath(name);
        }
        File dir = new File(gameDataDir, "databases");
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return new File(dir, name);
    }

    @Override
    public File getDir(String name, int mode) {
        if (gameDataDir == null) {
            return super.getDir(name, mode);
        }
        File dir = new File(gameDataDir, "app_" + name);
        if (!dir.isDirectory()) {
            dir.mkdirs();
        }
        return dir;
    }

    @Override
    public String getInternalStoragePath() {
        return getFilesDir().getAbsolutePath();
    }

    @Override
    public String getExternalStoragePath() {
        return getExternalFilesDir(null).getAbsolutePath();
    }

    private static File requireDir(String path, String label) throws IOException {
        if (path == null || path.isEmpty()) {
            throw new IOException("Missing " + label + " directory");
        }
        File dir = new File(path);
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("Could not create " + label + " directory: " + path);
        }
        return dir;
    }

    private AssetManager createGameAssets(File baseApk, ArrayList<String> splitApks)
            throws IOException {
        try {
            AssetManager assets = AssetManager.class.getDeclaredConstructor().newInstance();
            Method addAssetPath = AssetManager.class.getMethod("addAssetPath", String.class);
            Set<String> paths = new LinkedHashSet<>();
            paths.add(baseApk.getAbsolutePath());
            if (splitApks != null) {
                for (String split : splitApks) {
                    if (split != null && new File(split).isFile()) {
                        paths.add(split);
                    }
                }
            }
            String launcherPath = getPackageResourcePath();
            if (launcherPath != null && !launcherPath.isEmpty()) {
                paths.add(launcherPath);
            }
            for (String path : paths) {
                Object cookie = addAssetPath.invoke(assets, path);
                if (cookie instanceof Integer && ((Integer) cookie) == 0) {
                    throw new IOException("Android rejected asset path: " + path);
                }
            }
            return assets;
        } catch (IOException error) {
            throw error;
        } catch (Throwable error) {
            throw new IOException("Could not prepare Minecraft assets: " + describe(error));
        }
    }

    private void loadMinecraftLibraries(File libDir, String version) throws IOException {
        if (!libDir.isDirectory()) {
            throw new IOException("Minecraft library directory is missing");
        }
        File minecraft = new File(libDir, NativeRuntimeSupport.MINECRAFTPE);
        if (!minecraft.isFile() || minecraft.length() == 0) {
            throw new IOException("libminecraftpe.so is missing from the imported version");
        }

        boolean initializeBundledSdk = NativeRuntimeSupport.needsMallocRedirect(version);
        boolean modernRuntime = NativeRuntimeSupport.usesNativeLibraryBundle(version);
        boolean usesBundledMedia = NativeRuntimeSupport.usesBundledMediaDecoder(version);
        boolean hasTelemetry = NativeRuntimeSupport.hasBundledTelemetryLibrary(version);
        boolean loadHttpClient = NativeRuntimeSupport.requiresHttpClient(version);
        boolean loadPlayFab = loadHttpClient;

        validateRuntimeLibraries(
                libDir,
                version,
                initializeBundledSdk,
                modernRuntime,
                usesBundledMedia,
                loadHttpClient,
                loadPlayFab);

        writeStatus("launching", "Preparing native libraries...", 20);
        Log.i(TAG, "Preparing imported native libraries in " + libDir.getAbsolutePath());
        prepareImportedLibraries(libDir);

        final String providerVersion = version;
        XalInitTelemetry.setNativeLibraryPathProvider(() -> {
            try {
                return NativeRuntimeSupport.bundledTelemetryPath(
                        getApplicationContext(), providerVersion);
            } catch (Throwable error) {
                Log.w(TAG, "Unable to prepare libmaesdk.so", error);
                return null;
            }
        });

        String telemetryPath = null;
        if (initializeBundledSdk) {
            telemetryPath = NativeRuntimeSupport.bundledTelemetryPath(
                    getApplicationContext(), version);
            writeStatus("launching", "Linking Minecraft runtime...", 25);
            Log.i(TAG, "Loading Minecraft runtime graph from " + minecraft.getAbsolutePath());
            try {
                NativeBridgeHelper.loadMinecraftRuntime(
                        minecraft.getAbsolutePath(), telemetryPath);
                Log.i(TAG, "Minecraft runtime graph loaded");
            } catch (Throwable error) {
                throw new IOException("Failed to load the Minecraft runtime: "
                        + describe(error), error);
            }
        }

        if (loadHttpClient) {
            if (!initializeBundledSdk) {
                writeStatus("launching", "Loading " + NativeRuntimeSupport.CPP_SHARED, 27);
                loadCacheLibrary(libDir, NativeRuntimeSupport.CPP_SHARED);
            }
            writeStatus("launching", "Loading " + NativeRuntimeSupport.HTTP_CLIENT, 29);
            loadCacheLibrary(libDir, NativeRuntimeSupport.HTTP_CLIENT);
        }

        if (initializeBundledSdk) {
            writeStatus("launching", "Loading " + NativeRuntimeSupport.PLAYFAB, 31);
            Log.i(TAG, "Loading bundled " + NativeRuntimeSupport.PLAYFAB);
            loadBundledLibrary("PlayFabMultiplayer", NativeRuntimeSupport.PLAYFAB);
            if (hasTelemetry) {
                if (telemetryPath == null) {
                    telemetryPath = NativeRuntimeSupport.gxcoreLibraryPath(
                            getApplicationContext(), NativeRuntimeSupport.MAE_SDK);
                }
                writeStatus("launching", "Loading " + NativeRuntimeSupport.MAE_SDK, 33);
                Log.i(TAG, "Loading bundled " + NativeRuntimeSupport.MAE_SDK);
                loadAbsoluteLibrary(new File(telemetryPath), NativeRuntimeSupport.MAE_SDK);
            }
        }

        if (modernRuntime) {
            ArrayList<String> allLibs = new ArrayList<>();
            allLibs.add(NativeRuntimeSupport.CPP_SHARED);
            allLibs.add(NativeRuntimeSupport.FMOD);
            allLibs.add(NativeRuntimeSupport.MEDIA_DECODER);
            if (NativeRuntimeSupport.needsMallocRedirect(version)) {
                allLibs.add(NativeRuntimeSupport.MALLOC_REDIRECT);
            }
            allLibs.add(NativeRuntimeSupport.MINECRAFTPE);
            allLibs.add(NativeRuntimeSupport.PLAYFAB);
            allLibs.add(NativeRuntimeSupport.MAE_SDK);
            allLibs.add(NativeRuntimeSupport.GXCORE);

            Set<String> excludes = new HashSet<>();
            if (loadHttpClient) {
                excludes.add(NativeRuntimeSupport.CPP_SHARED);
                excludes.add(NativeRuntimeSupport.HTTP_CLIENT);
            }
            if (initializeBundledSdk) {
                excludes.add(NativeRuntimeSupport.PLAYFAB);
                excludes.add(NativeRuntimeSupport.MAE_SDK);
            }
            if (initializeBundledSdk || !hasTelemetry) {
                excludes.add(NativeRuntimeSupport.MAE_SDK);
            }
            if (!loadPlayFab) {
                excludes.add(NativeRuntimeSupport.PLAYFAB);
            }

            int index = 0;
            int total = 0;
            for (String name : allLibs) {
                if (!excludes.contains(name)) {
                    total++;
                }
            }
            for (String name : allLibs) {
                if (excludes.contains(name)) {
                    continue;
                }
                index++;
                int progress = 34 + (40 * (index - 1) / Math.max(total, 1));
                writeStatus("launching", "Loading " + name + "...", progress);
                Log.i(TAG, "Loading runtime library " + name + " (" + index + "/" + total + ")");
                loadRuntimeLibrary(libDir, name, usesBundledMedia, hasTelemetry);
            }
        } else {
            if (!loadHttpClient) {
                writeStatus("launching", "Loading " + NativeRuntimeSupport.CPP_SHARED, 28);
                loadCacheLibrary(libDir, NativeRuntimeSupport.CPP_SHARED);
            }
            writeStatus("launching", "Loading " + NativeRuntimeSupport.FMOD, 34);
            loadCacheLibrary(libDir, NativeRuntimeSupport.FMOD);
            writeStatus("launching", "Loading " + NativeRuntimeSupport.MEDIA_DECODER, 42);
            if (usesBundledMedia) {
                loadGxCoreLibrary(NativeRuntimeSupport.MEDIA_DECODER);
            } else {
                loadCacheLibrary(libDir, NativeRuntimeSupport.MEDIA_DECODER);
            }
            if (NativeRuntimeSupport.needsMallocRedirect(version)) {
                writeStatus("launching", "Loading " + NativeRuntimeSupport.MALLOC_REDIRECT, 52);
                loadCacheLibrary(libDir, NativeRuntimeSupport.MALLOC_REDIRECT);
            }
            writeStatus("launching", "Loading " + NativeRuntimeSupport.MINECRAFTPE, 68);
            loadCacheLibrary(libDir, NativeRuntimeSupport.MINECRAFTPE);
            writeStatus("launching", "Starting native runtime...", 73);
            bootstrapGxCoreLibrary();
        }

        writeStatus("launching", "Minecraft libraries loaded", 76);
    }

    private void validateRuntimeLibraries(
            File libDir,
            String version,
            boolean initializeBundledSdk,
            boolean modernRuntime,
            boolean usesBundledMedia,
            boolean loadHttpClient,
            boolean loadPlayFab) throws IOException {
        requireCacheLibrary(libDir, NativeRuntimeSupport.CPP_SHARED, version);
        requireCacheLibrary(libDir, NativeRuntimeSupport.FMOD, version);
        if (!usesBundledMedia) {
            requireCacheLibrary(libDir, NativeRuntimeSupport.MEDIA_DECODER, version);
        }
        if (NativeRuntimeSupport.needsMallocRedirect(version)) {
            requireCacheLibrary(libDir, NativeRuntimeSupport.MALLOC_REDIRECT, version);
        }
        requireCacheLibrary(libDir, NativeRuntimeSupport.MINECRAFTPE, version);
        if (loadHttpClient) {
            requireCacheLibrary(libDir, NativeRuntimeSupport.HTTP_CLIENT, version);
        }

        requireBundledLibrary(NativeRuntimeSupport.GXCORE, version);
        requireBundledLibrary(NativeRuntimeSupport.DISCORD, version);
        if (loadPlayFab || initializeBundledSdk) {
            requireBundledLibrary(NativeRuntimeSupport.PLAYFAB, version);
        }
        if (modernRuntime || initializeBundledSdk) {
            File bundle = NativeRuntimeSupport.bundledLibrary(
                    getApplicationContext(), NativeRuntimeSupport.GXCORE);
            if (!bundle.isFile() || bundle.length() == 0) {
                throw new IOException("Bundled libgxcore.so is missing from KS MCL");
            }
        }
    }

    private void requireCacheLibrary(File libDir, String name, String version)
            throws IOException {
        File lib = new File(libDir, name);
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("Minecraft " + (version == null || version.isEmpty()
                    ? "version" : version) + " is missing required library " + name
                    + " in the imported version");
        }
    }

    private void requireBundledLibrary(String fileName, String version) throws IOException {
        File lib = NativeRuntimeSupport.bundledLibrary(getApplicationContext(), fileName);
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("KS MCL runtime is missing bundled library " + fileName
                    + " required by Minecraft " + (version == null || version.isEmpty()
                    ? "version" : version));
        }
    }

    private void prepareImportedLibraries(File libDir) throws IOException {
        File[] files = libDir.listFiles();
        if (files == null) {
            throw new IOException("Could not read Minecraft library directory");
        }
        Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        int prepared = 0;
        for (File lib : files) {
            String name = lib.getName();
            if (!lib.isFile() || !name.endsWith(".so")
                    || NativeRuntimeSupport.isBundledLibrary(name)) {
                continue;
            }
            if (!NativeImageGuard.processIfNeeded(lib) || !NativeImageGuard.isPrepared(lib)) {
                String detail = NativeBridgeHelper.getLastLoadError();
                throw new IOException("Failed to prepare native library " + name
                        + (detail == null || detail.isEmpty() ? "" : " (" + detail + ")"));
            }
            ensureReadOnly(lib);
            prepared++;
        }
        if (prepared == 0) {
            throw new IOException("No arm64-v8a native libraries were found for this version");
        }
        Log.i(TAG, "Prepared " + prepared + " native libraries");
    }

    private void loadRuntimeLibrary(
            File libDir,
            String name,
            boolean usesBundledMedia,
            boolean hasTelemetry) throws IOException {
        if (NativeRuntimeSupport.CPP_SHARED.equals(name)
                || NativeRuntimeSupport.FMOD.equals(name)
                || NativeRuntimeSupport.MALLOC_REDIRECT.equals(name)
                || NativeRuntimeSupport.MINECRAFTPE.equals(name)) {
            loadCacheLibrary(libDir, name);
        } else if (NativeRuntimeSupport.MEDIA_DECODER.equals(name)) {
            if (usesBundledMedia) {
                loadGxCoreLibrary(name);
            } else {
                loadCacheLibrary(libDir, name);
            }
        } else if (NativeRuntimeSupport.PLAYFAB.equals(name)) {
            loadBundledLibrary("PlayFabMultiplayer", name);
        } else if (NativeRuntimeSupport.MAE_SDK.equals(name)) {
            if (!hasTelemetry) {
                return;
            }
            loadGxCoreLibrary(name);
        } else if (NativeRuntimeSupport.GXCORE.equals(name)) {
            bootstrapGxCoreLibrary();
        } else if (NativeRuntimeSupport.HTTP_CLIENT.equals(name)) {
            loadCacheLibrary(libDir, name);
        } else {
            throw new IOException("Unknown Minecraft runtime library: " + name);
        }
    }

    private void loadCacheLibrary(File libDir, String name) throws IOException {
        File lib = new File(libDir, name);
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("Missing required native library: " + name);
        }
        loadAbsoluteLibrary(lib, name);
    }

    private void loadAbsoluteLibrary(File lib, String name) throws IOException {
        try {
            ensureReadOnly(lib);
            Log.i(TAG, "System.load " + lib.getAbsolutePath());
            System.load(lib.getAbsolutePath());
            Log.i(TAG, "Loaded " + name);
        } catch (IOException error) {
            throw error;
        } catch (Throwable error) {
            throw new IOException("loadLibrary failed: " + name + " ("
                    + safeMessage(error) + ")", error);
        }
    }

    private void loadBundledLibrary(String simpleName, String fileName) throws IOException {
        try {
            Log.i(TAG, "System.loadLibrary " + simpleName);
            System.loadLibrary(simpleName);
            Log.i(TAG, "Loaded " + fileName);
        } catch (Throwable error) {
            throw new IOException("loadLibrary failed: " + fileName + " ("
                    + safeMessage(error) + ")", error);
        }
    }

    private void loadGxCoreLibrary(String fileName) throws IOException {
        String path = NativeRuntimeSupport.gxcoreLibraryPath(
                getApplicationContext(), fileName);
        loadAbsoluteLibrary(new File(path), fileName);
    }

    private void bootstrapGxCoreLibrary() throws IOException {
        writeStatus("launching", "Initializing libgxcore.so...", 74);
        Log.i(TAG, "Bootstrapping bundled libgxcore.so");
        try {
            if (!NativeBridgeHelper.bootstrapGxCore()) {
                String detail = NativeBridgeHelper.getLastLoadError();
                throw new IOException("Failed to bootstrap libgxcore.so"
                        + (detail == null || detail.isEmpty() ? "" : ": " + detail));
            }
            Log.i(TAG, "Bootstrapped bundled libgxcore.so");
        } catch (IOException error) {
            throw error;
        } catch (Throwable error) {
            throw new IOException("Failed to bootstrap libgxcore.so: " + safeMessage(error), error);
        }
    }

    private static void ensureReadOnly(File lib) throws IOException {
        if (!lib.isFile() || lib.length() == 0) {
            throw new IOException("Native library is missing or empty: " + lib.getName());
        }
        if (!lib.canRead() && !lib.setReadable(true, false)) {
            throw new IOException("Native library is not readable: " + lib.getName());
        }
        if (lib.canWrite() && !lib.setReadOnly()) {
            throw new IOException("Could not make native library read-only: " + lib.getName());
        }
    }

    private void writeStatus(String state, String status, int progress) {
        if (statusFile == null || statusFile.isEmpty()) {
            return;
        }
        synchronized (statusLock) {
            String content = "state=" + clean(state) + "\n"
                    + "status=" + clean(status) + "\n"
                    + "progress=" + progress + "\n";
            File target = new File(statusFile);
            File parent = target.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                Log.w(TAG, "Could not create status directory: " + parent);
                return;
            }
            appendLaunchLog(status);
            File temp = new File(statusFile + ".tmp");
            try {
                try (FileOutputStream output = new FileOutputStream(temp)) {
                    output.write(content.getBytes(StandardCharsets.UTF_8));
                    output.flush();
                    try {
                        output.getFD().sync();
                    } catch (IOException ignored) {
                    }
                }
                if (!temp.renameTo(target)) {
                    // Some filesystems do not replace an existing target on rename.
                    if (target.exists()) {
                        target.delete();
                    }
                    if (!temp.renameTo(target)) {
                        Log.w(TAG, "Could not publish launch status");
                    }
                }
            } catch (IOException error) {
                Log.w(TAG, "Could not write launch status", error);
                temp.delete();
            } finally {
                if (temp.exists()) {
                    temp.delete();
                }
            }
        }
    }

    private void appendLaunchLog(String status) {
        String timestamp = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
        String line = "[" + timestamp + "] " + clean(status) + "\n";
        try (FileWriter writer = new FileWriter(statusFile + ".log", true)) {
            writer.write(line);
        } catch (IOException error) {
            Log.w(TAG, "Could not append launch log", error);
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String safeMessage(Throwable error) {
        String message = describe(error);
        return message.length() > 400 ? message.substring(0, 400) + "..." : message;
    }

    private static String describe(Throwable error) {
        Throwable current = error;
        String message = null;
        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().trim().isEmpty()) {
                message = current.getMessage().trim();
            }
            current = current.getCause();
        }
        if (message == null) {
            message = error.getClass().getSimpleName();
        }
        return clean(message);
    }

    private static String describeFailure(Throwable error, String version) {
        String message = describe(error);
        String lower = message.toLowerCase();
        if (error instanceof UnsatisfiedLinkError
                || error.getClass().getName().contains("UnsatisfiedLinkError")
                || lower.contains("dlopen failed")
                || lower.contains("loadlibrary failed")) {
            message += " | Minecraft " + (version.isEmpty() ? "version" : version)
                    + " needs native libraries that are not available in the imported APK or KS MCL runtime.";
        }
        if (message.length() > 1400) {
            message = message.substring(0, 1400) + "...";
        }
        return message;
    }

}
