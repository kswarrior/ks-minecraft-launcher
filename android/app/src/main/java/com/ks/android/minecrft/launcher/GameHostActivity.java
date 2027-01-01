package com.ks.android.minecrft.launcher;

import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Insets;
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
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ReplacementSpan;
import android.util.Log;
import android.util.TypedValue;
import android.util.Xml;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.core.graphics.PathParser;

import com.mojang.minecraftpe.MainActivity;
import com.microsoft.xal.androidjava.XalInitTelemetry;

import org.conscrypt.Conscrypt;
import org.json.JSONArray;
import org.json.JSONObject;
import org.levimc.launcher.util.NativeBridgeHelper;
import org.levimc.launcher.util.NativeImageGuard;
import org.xmlpull.v1.XmlPullParser;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.StringReader;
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
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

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
    static final String EXTRA_MENU_CARD_BLUR = "ks.menu_card_blur";
    static final String EXTRA_MENU_CARD_OPACITY = "ks.menu_card_opacity";
    static final String EXTRA_MENU_SURFACE_STYLE = "ks.menu_surface_style";
    static final String EXTRA_MENU_BUTTON_STYLE = "ks.menu_button_style";
    static final String EXTRA_MENU_DROPDOWN_STYLE = "ks.menu_dropdown_style";
    static final String EXTRA_MENU_TOGGLE_STYLE = "ks.menu_toggle_style";
    static final String EXTRA_MENU_SLIDER_STYLE = "ks.menu_slider_style";
    static final String EXTRA_MENU_CARD_STYLE = "ks.menu_card_style";
    static final String EXTRA_PLUGIN_FEATURES = "ks.plugin_features";
    static final String EXTRA_PLUGINS = "ks.plugins";
    private static final int DEFAULT_THEME_COLOR = 0xFF006400;
    private static final float DEFAULT_MENU_BLUR = 18f;
    private static final float DEFAULT_MENU_OPACITY = 78f;
    private static final float DEFAULT_CARD_BLUR = 18f;
    private static final float DEFAULT_CARD_OPACITY = 78f;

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
    private static final int OVERLAY_STYLE_DARK = 0;
    private static final int OVERLAY_STYLE_TRANSPARENT = 1;
    private static final int OVERLAY_STYLE_THEME_SHADE = 2;
    private static final int[] MENU_THEME_COLORS = {
            0xFF006400, 0xFFFF3B30, 0xFFFF9500, 0xFFFFCC00,
            0xFF34C759, 0xFF00C7BE, 0xFF007AFF, 0xFF5856D6,
            0xFFAF52DE, 0xFFFF2D55, 0xFF8E8E93
    };
    private static final String[] OVERLAY_STYLE_LABELS = {
            "Dark", "Transparent", "Theme shade"
    };
    private static final int[] OVERLAY_STYLE_VALUES = {
            OVERLAY_STYLE_DARK, OVERLAY_STYLE_TRANSPARENT, OVERLAY_STYLE_THEME_SHADE
    };

    private int overlayAccent = DEFAULT_THEME_COLOR;
    private float overlayMenuBlur = DEFAULT_MENU_BLUR;
    private float overlayMenuOpacity = DEFAULT_MENU_OPACITY;
    private float overlayCardBlur = DEFAULT_CARD_BLUR;
    private float overlayCardOpacity = DEFAULT_CARD_OPACITY;
    private int overlayMenuSurfaceStyle = OVERLAY_STYLE_TRANSPARENT;
    private int overlayButtonStyle = OVERLAY_STYLE_TRANSPARENT;
    private int overlayDropdownStyle = OVERLAY_STYLE_TRANSPARENT;
    private int overlayToggleStyle = OVERLAY_STYLE_TRANSPARENT;
    private int overlaySliderStyle = OVERLAY_STYLE_TRANSPARENT;
    private int overlayCardStyle = OVERLAY_STYLE_TRANSPARENT;
    private int modeMenuSidebarWidth;
    private SidebarBackdropDrawable modeMenuLeftBackground;
    private SidebarBackdropDrawable modeMenuRightBackground;
    private Bitmap currentBackdropBitmap;
    private Bitmap currentCardBackdropBitmap;
    private ImageView menuBlurLayer;
    private final ArrayList<BackdropBinding> backdropBindings = new ArrayList<>();
    private View activeModeDialog;
    private View activeAddControlMenu;
    private FrameLayout modeMenuOverlay;
    private View modeMenuScrim;
    private View modeMenuLeft;
    private View modeMenuRight;
    private ImageView modeMenuButton;
    private LinearLayout fullbrightButton;
    private Switch fullbrightSwitch;
    private LinearLayout noDisconnectButton;
    private Switch noDisconnectSwitch;
    private boolean modeMenuOpen;
    private int menuCaptureToken;
    private boolean fullbrightEnabled;
    private boolean noDisconnectEnabled;
    private final ArrayList<PluginDef> pluginDefs = new ArrayList<>();
    private final ArrayList<PluginFeatureDef> pluginFeatures = new ArrayList<>();
    private final Map<String, PluginFeatureDef> pluginFeatureById = new HashMap<>();
    private WebView pluginWebView;
    private boolean pluginWebViewReady;
    private final ArrayDeque<String> pendingPluginScripts = new ArrayDeque<>();
    private volatile PluginFeatureDef activeScriptFeature;
    private LinearLayout modeMenuLeftList;
    private LinearLayout modeMenuRightList;
    private LinearLayout modeMenuLeftFeatures;
    private LinearLayout leftControlPanel;
    private LinearLayout leftHudPanel;
    private LinearLayout leftThemePanel;
    private LinearLayout leftFeaturePanel;
    private int leftMenuTabIndex;
    private final ArrayList<View> themeColorSwatches = new ArrayList<>();
    private final ArrayList<Integer> themeColorValues = new ArrayList<>();
    private EditText themeCustomColorInput;
    private TextView themeApplyButton;
    private ThemeStyleGroup themeSurfaceGroup;
    private ThemeStyleGroup themeButtonGroup;
    private ThemeStyleGroup themeDropdownGroup;
    private ThemeStyleGroup themeToggleGroup;
    private ThemeStyleGroup themeSliderGroup;
    private ThemeStyleGroup themeCardGroup;
    private ConfigSliderRow themeBlurSlider;
    private ConfigSliderRow themeOpacitySlider;
    private ConfigSliderRow themeCardBlurSlider;
    private ConfigSliderRow themeCardOpacitySlider;
    private final Handler themeHandler = new Handler(Looper.getMainLooper());
    private final Runnable themeBackdropRefreshRunnable = this::refreshMenuBackdropForTheme;
    private TextView controlDropdownLabel;
    private ScrollView controlDropdownContainer;
    private LinearLayout controlDropdownList;
    private ValueAnimator controlDropdownAnimator;
    private boolean controlDropdownOpen;
    private TextView screenTapLeftChip;
    private TextView screenTapRightChip;
    private TextView screenTapNoneChip;
    private int screenTapAction = 1;
    private FrameLayout controlOverlayLayer;
    private FrameLayout hudOverlayLayer;
    private View controlEditorTopBar;
    private boolean controlEditorActive;
    private View hudEditorTopBar;
    private boolean hudEditorActive;
    private View activeHudImportMenu;
    private final ArrayList<HudItem> hudItems = new ArrayList<>();
    private final Handler hudStatsHandler = new Handler(Looper.getMainLooper());
    private long hudLastCpuTotalTicks = -1L;
    private long hudLastCpuIdleTicks = -1L;
    private int hudLastCpuPercent = -1;
    private int hudLastGpuPercent = -1;
    private String hudLastRamText = "--";
    private final Runnable hudStatsRunnable = new Runnable() {
        @Override
        public void run() {
            if (hudOverlayLayer == null || !runtimeStarted || failed) {
                return;
            }
            updateHudStats();
            hudStatsHandler.postDelayed(this, 500L);
        }
    };
    private long hudFpsLastFrameCount = -1L;
    private long hudFpsLastSampleNanos;
    private int hudLastFps = -1;
    private boolean hudFpsTracking;
    private boolean hudFpsHookInstalled;
    private View controlConfigPage;
    private View hudConfigPage;
    private FrameLayout configKeyPage;
    private ControlItem configControlItem;
    private EditText configNameInput;
    private TextView configNamePreview;
    private final ArrayList<String> controlSvgNames = new ArrayList<>();
    private final Map<String, String> controlSvgMarkup = new HashMap<>();
    private boolean controlSvgsLoaded;
    private static final Map<String, SvgVector> svgVectorCache = new HashMap<>();
    private static final int SVG_COLOR_CURRENT = Integer.MIN_VALUE;
    private static final Pattern CONTROL_SVG_PATTERN = Pattern.compile(
            "(?is)<svg\\b[^>]*>.*?</svg>|\\[svg:([a-zA-Z0-9_\\-]+)\\]");
    private static final Pattern SVG_TRANSFORM_PATTERN = Pattern.compile(
            "([a-zA-Z]+)\\s*\\(([^)]*)\\)");
    private TextView configKeyButton;
    private TextView configBgColorButton;
    private TextView configTextColorButton;
    private TextView configBorderColorButton;
    private final ArrayList<TextView> configKeyChips = new ArrayList<>();
    private final ArrayList<Integer> configKeyChipCodes = new ArrayList<>();
    private final ArrayList<TextView> configBorderChips = new ArrayList<>();
    private final ArrayList<Switch> configModeToggles = new ArrayList<>();
    private ConfigSliderRow configXSlider;
    private ConfigSliderRow configYSlider;
    private boolean updatingConfigControls;
    private int dynamicFeatureCounter;
    private final ArrayList<ControlPreset> controlPresets = new ArrayList<>();
    private final Map<Integer, Integer> controlHeldKeyCounts = new HashMap<>();
    private ControlPreset activeControlPreset;
    private int controlIdCounter;
    private static final int REQUEST_IMPORT_CONTROL_PRESET = 0x4B60;
    private static final int REQUEST_EXPORT_CONTROL_PRESET = 0x4B61;
    private String pendingExportControlJson;
    private String pendingExportControlName;
    private final Handler controlClickHandler = new Handler(Looper.getMainLooper());
    private final Handler controlVisibilityHandler = new Handler(Looper.getMainLooper());
    private final Runnable controlVisibilityRunnable = new Runnable() {
        @Override
        public void run() {
            if (controlOverlayLayer == null || !runtimeStarted || failed) {
                return;
            }
            refreshControlVisibility(false);
            controlVisibilityHandler.postDelayed(this, 300L);
        }
    };
    private int controlPulseGeneration;
    private boolean controlInWorld;
    private int syntheticTouchPointerId = -1;
    private float syntheticTouchDownX;
    private float syntheticTouchDownY;
    private float syntheticTouchLastX;
    private float syntheticTouchLastY;
    private float syntheticTouchAccumX;
    private float syntheticTouchAccumY;
    private float syntheticTouchLookRemainderX;
    private float syntheticTouchLookRemainderY;
    private boolean syntheticTouchMoved;
    private boolean syntheticTouchGameplay;
    private boolean syntheticTouchPrimaryDown;
    private boolean syntheticTouchHoldArmed;
    private boolean syntheticTouchHoldTriggered;
    private boolean syntheticTouchHotbar;
    private int syntheticTouchActiveButton;
    private volatile boolean nativeCursorLocked;
    private float syntheticMouseX = Float.NaN;
    private float syntheticMouseY = Float.NaN;
    private int syntheticMouseButtonsDown;
    private long syntheticMouseGestureDownTime;
    private boolean syntheticMouseGestureRelative;
    private final Map<Integer, Integer> syntheticMouseButtonCounts = new HashMap<>();
    private final Handler syntheticTouchHandler = new Handler(Looper.getMainLooper());
    private final Runnable syntheticTouchHoldRunnable = this::triggerSyntheticTouchHold;
    private final Handler pluginHandler = new Handler(Looper.getMainLooper());
    private final Object statusLock = new Object();

    private static final class PluginDef {
        String id = "";
        String name = "";
        String script = "";
        boolean scriptQueued;
    }

    private static final class ControlKeyBinding {
        String label;
        int keyCode;
        int delayMs;

        ControlKeyBinding(String label, int keyCode, int delayMs) {
            this.label = label == null ? "" : label;
            this.keyCode = keyCode;
            this.delayMs = Math.max(0, Math.min(10000, delayMs));
        }
    }

    private static final class ControlItem {
        String id = "";
        String type = "button";
        String label = "Button";
        String keyName = "Unassigned";
        int keyCode = 0;
        final ArrayList<ControlKeyBinding> keys = new ArrayList<>();
        float x = 0.5f;
        float y = 0.5f;
        int backgroundColor = 0xDD242A32;
        int textColor = 0xFFFFFFFF;
        int borderColor = 0x99FFFFFF;
        float blur = 0f;
        float opacity = 100f;
        float cornerRadius = 10f;
        float ballWidth = 40f;
        float ballHeight = 40f;
        float ballRadius = 20f;
        int borderSides = 15;
        float width = 78f;
        float height = 52f;
        int actionModes = 8;
        int clickDurationMs = 100;
        boolean showInGame = true;
        boolean showOutGame = true;
    }

    private static final int CONTROL_BORDER_TOP = 1;
    private static final int CONTROL_BORDER_RIGHT = 2;
    private static final int CONTROL_BORDER_BOTTOM = 4;
    private static final int CONTROL_BORDER_LEFT = 8;
    private static final int CONTROL_BORDER_ALL = 15;
    private static final int CONTROL_ACTION_HOLD = 1;
    private static final int CONTROL_ACTION_CLICK = 2;
    private static final int CONTROL_ACTION_DOUBLE = 4;
    private static final int CONTROL_ACTION_SINGLE = 8;
    private static final int CONTROL_ACTION_AUTO = 16;
    private static final int CONTROL_ACTION_ALL = 31;

    private static final int CONFIG_PAGE_MAX_WIDTH_DP = 560;
    private static final int CONFIG_PAGE_MAX_HEIGHT_DP = 620;
    private static final int SCREEN_TAP_NONE = 0;
    private static final int SCREEN_TAP_LEFT = 1;
    private static final int SCREEN_TAP_RIGHT = 2;
    private static final int CONTROL_MOUSE_LEFT = -1;
    private static final int CONTROL_MOUSE_RIGHT = -2;
    private static final int CONTROL_MOUSE_MIDDLE = -3;
    private static final int CONTROL_MOUSE_BACK = -4;
    private static final int CONTROL_MOUSE_FORWARD = -5;
    private static final long GAMEPLAY_TOUCH_HOLD_MS = 350L;
    private static final int CONTROL_MOUSE_SCROLL_UP = -6;
    private static final int CONTROL_MOUSE_SCROLL_DOWN = -7;

    private interface ControlProgressCallback {
        void onValue(int value);
    }

    private interface ControlColorCallback {
        void onColor(int color);
    }

    private interface ControlToggleCallback {
        boolean onToggle(boolean next);
    }

    private static final class ThemeStyleChip {
        final int style;
        final TextView view;

        ThemeStyleChip(int style, TextView view) {
            this.style = style;
            this.view = view;
        }
    }

    private static final class ThemeStyleGroup {
        LinearLayout view;
        final ArrayList<ThemeStyleChip> chips = new ArrayList<>();
    }

    private static final class ConfigSliderRow {
        LinearLayout view;
        SeekBar seekBar;
        TextView valueView;
        int min;
        String suffix;

        void setValueSilently(int value) {
            int clamped = Math.max(min, Math.min(min + seekBar.getMax(), value));
            seekBar.setProgress(clamped - min);
            valueView.setText(clamped + suffix);
        }
    }

    private static final class ControlPreset {
        String name = "Default";
        final ArrayList<ControlItem> items = new ArrayList<>();
    }

    private static final class HudItem {
        String id = "";
        String label = "";
        float x = 0.02f;
        float y = 0.04f;
        boolean enabled;
        int backgroundColor = 0xB3000000;
        int textColor = 0xFFFFFFFF;
        int borderColor = 0x66FFFFFF;
        float blur = 0f;
        float opacity = 100f;
        float cornerRadius = 6f;
        int borderSides = 15;
        float slotSize = 30f;
        View view;
    }

    private static final class HudInventorySlot {
        String name = "";
        int count;
    }

    private static final class HudInventoryData {
        boolean available;
        int selected = -1;
        final HudInventorySlot[] slots = new HudInventorySlot[36];
    }

    private final class InventoryHudView extends View {
        private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cellBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint selectedBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint itemTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint countTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint countBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint messagePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final RectF countRect = new RectF();
        private HudInventoryData data = new HudInventoryData();
        private int textColor = 0xFFFFFFFF;
        private int borderColor = 0x66FFFFFF;
        private float opacity = 100f;
        private float slotSizeDp = 30f;

        InventoryHudView(Context context) {
            super(context);
            cellPaint.setStyle(Paint.Style.FILL);
            cellBorderPaint.setStyle(Paint.Style.STROKE);
            cellBorderPaint.setStrokeWidth(Math.max(1f, dp(1)));
            selectedBorderPaint.setStyle(Paint.Style.STROKE);
            selectedBorderPaint.setStrokeWidth(Math.max(2f, dp(2)));
            itemTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
            itemTextPaint.setTextAlign(Paint.Align.CENTER);
            countTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
            countTextPaint.setTextAlign(Paint.Align.RIGHT);
            countBgPaint.setStyle(Paint.Style.FILL);
            messagePaint.setTextAlign(Paint.Align.CENTER);
            setWillNotDraw(false);
        }

        void setHudColors(int text, int border, float opacityValue,
                float slotSize) {
            textColor = text;
            borderColor = border;
            opacity = clampRange(opacityValue, 0f, 100f);
            boolean sizeChanged = Math.abs(slotSizeDp - slotSize) > 0.01f;
            slotSizeDp = clampRange(slotSize, 20f, 48f);
            if (sizeChanged) {
                requestLayout();
            }
            invalidate();
        }

        void setInventoryData(String raw) {
            HudInventoryData next = new HudInventoryData();
            if (raw != null && raw.startsWith("V1\n")) {
                next.available = true;
                String[] lines = raw.split("\n");
                for (int i = 1; i < lines.length; i++) {
                    String line = lines[i];
                    if (line.isEmpty()) {
                        continue;
                    }
                    if (line.startsWith("S|")) {
                        try {
                            next.selected = Integer.parseInt(line.substring(2));
                        } catch (NumberFormatException ignored) {
                            next.selected = -1;
                        }
                        continue;
                    }
                    String[] parts = line.split("\\|", 3);
                    if (parts.length < 3) {
                        continue;
                    }
                    try {
                        int slot = Integer.parseInt(parts[0]);
                        int count = Integer.parseInt(parts[1]);
                        if (slot < 0 || slot >= next.slots.length
                                || parts[2].isEmpty()) {
                            continue;
                        }
                        HudInventorySlot entry = new HudInventorySlot();
                        entry.name = parts[2];
                        entry.count = Math.max(1, count);
                        next.slots[slot] = entry;
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            data = next;
            invalidate();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int cell = dp(Math.round(slotSizeDp));
            int gap = dp(3);
            int padding = dp(5);
            int width = padding * 2 + cell * 9 + gap * 8;
            int height = padding * 2 + cell * 4 + gap * 3;
            setMeasuredDimension(
                    resolveSize(width, widthMeasureSpec),
                    resolveSize(height, heightMeasureSpec));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            final int cell = dp(Math.round(slotSizeDp));
            final int gap = dp(3);
            final int padding = dp(5);
            final int radius = dp(4);
            final int fillEmpty = scaleColorAlpha(0x40000000, opacity);
            final int fillOccupied = scaleColorAlpha(0x66000000, opacity);
            final int border = scaleColorAlpha(borderColor, opacity);
            final int text = scaleColorAlpha(textColor, opacity);
            cellPaint.setColor(fillOccupied);
            cellBorderPaint.setColor((border & 0x00FFFFFF)
                    | (Math.round(Color.alpha(border) * 0.6f) << 24));
            selectedBorderPaint.setColor(text);
            countBgPaint.setColor(scaleColorAlpha(0xCC000000, opacity));
            countTextPaint.setColor(text);

            for (int row = 0; row < 4; row++) {
                for (int col = 0; col < 9; col++) {
                    final int slotIndex = row < 3
                            ? 9 + row * 9 + col : col;
                    final int left = padding + col * (cell + gap);
                    final int top = padding + row * (cell + gap);
                    rect.set(left, top, left + cell, top + cell);
                    HudInventorySlot slot = data.slots[slotIndex];
                    cellPaint.setColor(slot == null ? fillEmpty : fillOccupied);
                    canvas.drawRoundRect(rect, radius, radius, cellPaint);
                    canvas.drawRoundRect(rect, radius, radius, cellBorderPaint);
                    if (slotIndex == data.selected) {
                        canvas.drawRoundRect(rect, radius, radius,
                                selectedBorderPaint);
                    }
                    if (slot == null) {
                        continue;
                    }

                    float textSize = Math.max(dp(6), cell * 0.23f);
                    itemTextPaint.setTextSize(textSize);
                    itemTextPaint.setColor(text);
                    CharSequence label = TextUtils.ellipsize(
                            prettyInventoryName(slot.name), itemTextPaint,
                            Math.max(1f, cell - dp(4)),
                            TextUtils.TruncateAt.END);
                    float labelBaseline = top + cell * 0.64f;
                    canvas.drawText(label.toString(), left + cell / 2f,
                            labelBaseline, itemTextPaint);

                    if (slot.count > 1) {
                        String countText = String.valueOf(slot.count);
                        float countSize = Math.max(dp(6), cell * 0.27f);
                        countTextPaint.setTextSize(countSize);
                        float textWidth = countTextPaint.measureText(countText);
                        float badgeWidth = textWidth + dp(4);
                        float badgeHeight = countSize + dp(2);
                        countRect.set(left + cell - badgeWidth - dp(1), top + dp(1),
                                left + cell - dp(1), top + dp(1) + badgeHeight);
                        canvas.drawRoundRect(countRect, dp(2), dp(2), countBgPaint);
                        canvas.drawText(countText,
                                left + cell - dp(3),
                                countRect.top + countSize * 0.88f,
                                countTextPaint);
                    }
                }
            }

            if (!data.available) {
                messagePaint.setColor(scaleColorAlpha(textColor,
                        opacity * 0.78f));
                messagePaint.setTextSize(dp(9));
                messagePaint.setTypeface(Typeface.DEFAULT_BOLD);
                canvas.drawText("Inventory unavailable",
                        getWidth() / 2f, getHeight() / 2f - dp(2),
                        messagePaint);
                messagePaint.setTextSize(dp(7));
                messagePaint.setTypeface(Typeface.DEFAULT);
                canvas.drawText("Open a world to view items",
                        getWidth() / 2f, getHeight() / 2f + dp(10),
                        messagePaint);
            }
        }
    }

    private static String prettyInventoryName(String raw) {
        if (raw == null) {
            return "";
        }
        String name = raw;
        if (name.startsWith("minecraft:")) {
            name = name.substring(10);
        }
        return name.replace('_', ' ');
    }

    private interface ControlNameCallback {
        void onName(String name);
    }

    private interface ModeDialogPositive {
        void onClick(Runnable dismiss);
    }

    private static final class ControlKeyDef {
        final String label;
        final int keyCode;

        ControlKeyDef(String label, int keyCode) {
            this.label = label;
            this.keyCode = keyCode;
        }
    }

    private static ControlKeyDef[] controlKeyRow(Object... entries) {
        ControlKeyDef[] row = new ControlKeyDef[entries.length / 2];
        for (int i = 0; i + 1 < entries.length; i += 2) {
            row[i / 2] = new ControlKeyDef(
                    (String) entries[i], ((Integer) entries[i + 1]).intValue());
        }
        return row;
    }

    private static final ControlKeyDef[][] CONTROL_KEY_ROWS = {
            controlKeyRow(
                    "Esc", KeyEvent.KEYCODE_ESCAPE,
                    "F1", KeyEvent.KEYCODE_F1, "F2", KeyEvent.KEYCODE_F2,
                    "F3", KeyEvent.KEYCODE_F3, "F4", KeyEvent.KEYCODE_F4,
                    "F5", KeyEvent.KEYCODE_F5, "F6", KeyEvent.KEYCODE_F6,
                    "F7", KeyEvent.KEYCODE_F7, "F8", KeyEvent.KEYCODE_F8,
                    "F9", KeyEvent.KEYCODE_F9, "F10", KeyEvent.KEYCODE_F10,
                    "F11", KeyEvent.KEYCODE_F11, "F12", KeyEvent.KEYCODE_F12,
                    "PrtSc", KeyEvent.KEYCODE_SYSRQ, "Break", KeyEvent.KEYCODE_BREAK),
            controlKeyRow(
                    "`", KeyEvent.KEYCODE_GRAVE,
                    "1", KeyEvent.KEYCODE_1, "2", KeyEvent.KEYCODE_2,
                    "3", KeyEvent.KEYCODE_3, "4", KeyEvent.KEYCODE_4,
                    "5", KeyEvent.KEYCODE_5, "6", KeyEvent.KEYCODE_6,
                    "7", KeyEvent.KEYCODE_7, "8", KeyEvent.KEYCODE_8,
                    "9", KeyEvent.KEYCODE_9, "0", KeyEvent.KEYCODE_0,
                    "-", KeyEvent.KEYCODE_MINUS, "=", KeyEvent.KEYCODE_EQUALS,
                    "Backspace", KeyEvent.KEYCODE_DEL),
            controlKeyRow(
                    "Tab", KeyEvent.KEYCODE_TAB,
                    "Q", KeyEvent.KEYCODE_Q, "W", KeyEvent.KEYCODE_W,
                    "E", KeyEvent.KEYCODE_E, "R", KeyEvent.KEYCODE_R,
                    "T", KeyEvent.KEYCODE_T, "Y", KeyEvent.KEYCODE_Y,
                    "U", KeyEvent.KEYCODE_U, "I", KeyEvent.KEYCODE_I,
                    "O", KeyEvent.KEYCODE_O, "P", KeyEvent.KEYCODE_P,
                    "[", KeyEvent.KEYCODE_LEFT_BRACKET,
                    "]", KeyEvent.KEYCODE_RIGHT_BRACKET,
                    "\\", KeyEvent.KEYCODE_BACKSLASH),
            controlKeyRow(
                    "Caps", KeyEvent.KEYCODE_CAPS_LOCK,
                    "A", KeyEvent.KEYCODE_A, "S", KeyEvent.KEYCODE_S,
                    "D", KeyEvent.KEYCODE_D, "F", KeyEvent.KEYCODE_F,
                    "G", KeyEvent.KEYCODE_G, "H", KeyEvent.KEYCODE_H,
                    "J", KeyEvent.KEYCODE_J, "K", KeyEvent.KEYCODE_K,
                    "L", KeyEvent.KEYCODE_L, ";", KeyEvent.KEYCODE_SEMICOLON,
                    "'", KeyEvent.KEYCODE_APOSTROPHE,
                    "Enter", KeyEvent.KEYCODE_ENTER),
            controlKeyRow(
                    "Shift", KeyEvent.KEYCODE_SHIFT_LEFT,
                    "Z", KeyEvent.KEYCODE_Z, "X", KeyEvent.KEYCODE_X,
                    "C", KeyEvent.KEYCODE_C, "V", KeyEvent.KEYCODE_V,
                    "B", KeyEvent.KEYCODE_B, "N", KeyEvent.KEYCODE_N,
                    "M", KeyEvent.KEYCODE_M, ",", KeyEvent.KEYCODE_COMMA,
                    ".", KeyEvent.KEYCODE_PERIOD, "/", KeyEvent.KEYCODE_SLASH),
            controlKeyRow(
                    "Ctrl", KeyEvent.KEYCODE_CTRL_LEFT,
                    "Alt", KeyEvent.KEYCODE_ALT_LEFT,
                    "Space", KeyEvent.KEYCODE_SPACE,
                    "Meta", KeyEvent.KEYCODE_META_LEFT),
            controlKeyRow(
                    "Insert", KeyEvent.KEYCODE_INSERT,
                    "Delete", KeyEvent.KEYCODE_FORWARD_DEL,
                    "Home", KeyEvent.KEYCODE_MOVE_HOME,
                    "End", KeyEvent.KEYCODE_MOVE_END,
                    "PgUp", KeyEvent.KEYCODE_PAGE_UP,
                    "PgDn", KeyEvent.KEYCODE_PAGE_DOWN,
                    "Up", KeyEvent.KEYCODE_DPAD_UP,
                    "Down", KeyEvent.KEYCODE_DPAD_DOWN,
                    "Left", KeyEvent.KEYCODE_DPAD_LEFT,
                    "Right", KeyEvent.KEYCODE_DPAD_RIGHT),
            controlKeyRow(
                    "NumLock", KeyEvent.KEYCODE_NUM_LOCK,
                    "Num 0", KeyEvent.KEYCODE_NUMPAD_0,
                    "Num 1", KeyEvent.KEYCODE_NUMPAD_1,
                    "Num 2", KeyEvent.KEYCODE_NUMPAD_2,
                    "Num 3", KeyEvent.KEYCODE_NUMPAD_3,
                    "Num 4", KeyEvent.KEYCODE_NUMPAD_4,
                    "Num 5", KeyEvent.KEYCODE_NUMPAD_5,
                    "Num 6", KeyEvent.KEYCODE_NUMPAD_6,
                    "Num 7", KeyEvent.KEYCODE_NUMPAD_7,
                    "Num 8", KeyEvent.KEYCODE_NUMPAD_8,
                    "Num 9", KeyEvent.KEYCODE_NUMPAD_9),
            controlKeyRow(
                    "Num /", KeyEvent.KEYCODE_NUMPAD_DIVIDE,
                    "Num *", KeyEvent.KEYCODE_NUMPAD_MULTIPLY,
                    "Num -", KeyEvent.KEYCODE_NUMPAD_SUBTRACT,
                    "Num +", KeyEvent.KEYCODE_NUMPAD_ADD,
                    "Num .", KeyEvent.KEYCODE_NUMPAD_DOT,
                    "Num ,", KeyEvent.KEYCODE_NUMPAD_COMMA,
                    "Num Enter", KeyEvent.KEYCODE_NUMPAD_ENTER,
                    "Num =", KeyEvent.KEYCODE_NUMPAD_EQUALS,
                    "Num (", KeyEvent.KEYCODE_NUMPAD_LEFT_PAREN,
                    "Num )", KeyEvent.KEYCODE_NUMPAD_RIGHT_PAREN),
            controlKeyRow(
                    "Mouse Left", CONTROL_MOUSE_LEFT,
                    "Mouse Right", CONTROL_MOUSE_RIGHT,
                    "Mouse Middle", CONTROL_MOUSE_MIDDLE,
                    "Scroll Up", CONTROL_MOUSE_SCROLL_UP,
                    "Scroll Down", CONTROL_MOUSE_SCROLL_DOWN,
                    "Mouse Back", CONTROL_MOUSE_BACK,
                    "Mouse Forward", CONTROL_MOUSE_FORWARD)
    };

    private static final class PluginFeatureDef {
        PluginDef plugin;
        String key = "";
        String id = "";
        String name = "";
        String side = "";
        String type = "button";
        String script = "";
        String handler = "";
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
            overlayMenuOpacity = Math.max(0f, Math.min(100f,
                    launchIntent.getFloatExtra(EXTRA_MENU_OPACITY, DEFAULT_MENU_OPACITY)));
            overlayCardBlur = Math.max(0f, Math.min(40f,
                    launchIntent.getFloatExtra(EXTRA_MENU_CARD_BLUR, DEFAULT_CARD_BLUR)));
            overlayCardOpacity = Math.max(0f, Math.min(100f,
                    launchIntent.getFloatExtra(EXTRA_MENU_CARD_OPACITY, DEFAULT_CARD_OPACITY)));
            overlayMenuSurfaceStyle = clampOverlayStyle(
                    launchIntent.getIntExtra(EXTRA_MENU_SURFACE_STYLE,
                            OVERLAY_STYLE_TRANSPARENT));
            overlayButtonStyle = clampOverlayStyle(
                    launchIntent.getIntExtra(EXTRA_MENU_BUTTON_STYLE,
                            OVERLAY_STYLE_TRANSPARENT));
            overlayDropdownStyle = clampOverlayStyle(
                    launchIntent.getIntExtra(EXTRA_MENU_DROPDOWN_STYLE,
                            OVERLAY_STYLE_TRANSPARENT));
            overlayToggleStyle = clampOverlayStyle(
                    launchIntent.getIntExtra(EXTRA_MENU_TOGGLE_STYLE,
                            OVERLAY_STYLE_TRANSPARENT));
            overlaySliderStyle = clampOverlayStyle(
                    launchIntent.getIntExtra(EXTRA_MENU_SLIDER_STYLE,
                            OVERLAY_STYLE_TRANSPARENT));
            overlayCardStyle = clampOverlayStyle(
                    launchIntent.getIntExtra(EXTRA_MENU_CARD_STYLE,
                            OVERLAY_STYLE_TRANSPARENT));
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
            try {
                int fpsSlots = nativeInstallFpsHook();
                if (fpsSlots > 0) {
                    hudFpsHookInstalled = true;
                    Log.i(TAG, "FPS frame hook ready on " + fpsSlots
                            + " GOT slot(s)");
                }
            } catch (Throwable error) {
                Log.w(TAG, "Unable to install FPS frame hook", error);
            }
            try {
                int inventoryHook = nativeInstallInventoryHook();
                Log.i(TAG, "Inventory hook "
                        + (inventoryHook > 0 ? "installed" : "not available"));
            } catch (Throwable error) {
                Log.w(TAG, "Unable to install inventory hook", error);
            }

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

    private static final class BackdropBinding {
        final View view;
        final SidebarBackdropDrawable drawable;
        final boolean fullScreen;

        BackdropBinding(View view, SidebarBackdropDrawable drawable, boolean fullScreen) {
            this.view = view;
            this.drawable = drawable;
            this.fullScreen = fullScreen;
        }
    }

    private SidebarBackdropDrawable modeSurfaceDrawable(int radiusPx, int strokeColor,
            int strokeWidthPx) {
        return new SidebarBackdropDrawable(radiusPx, menuOverlayColor(),
                strokeColor, strokeWidthPx);
    }

    private SidebarBackdropDrawable elementSurfaceDrawable(int style, int radiusPx,
            int darkFill, int strokeColor, int strokeWidthPx) {
        return new SidebarBackdropDrawable(radiusPx,
                overlayElementFill(style, darkFill), strokeColor, strokeWidthPx);
    }

    private int cardFillColor() {
        if (overlayCardStyle == OVERLAY_STYLE_TRANSPARENT) {
            return 0x00000000;
        }
        int alpha = Math.round(Math.max(0f, Math.min(100f, overlayCardOpacity))
                * 255f / 100f);
        alpha = Math.max(0, Math.min(255, alpha));
        int rgb = overlayCardStyle == OVERLAY_STYLE_THEME_SHADE
                ? (overlayAccent & 0x00FFFFFF) : 0x0015181D;
        return (alpha << 24) | rgb;
    }

    private SidebarBackdropDrawable modeCardDrawable(int radiusPx) {
        SidebarBackdropDrawable drawable = new SidebarBackdropDrawable(
                radiusPx, cardFillColor(), overlayElementBorder(overlayCardStyle), dp(1));
        drawable.setCardSurface(true);
        return drawable;
    }

    private void bindModeBackdrop(View view, SidebarBackdropDrawable drawable,
            boolean fullScreen) {
        if (view == null || drawable == null) {
            return;
        }
        BackdropBinding binding = new BackdropBinding(view, drawable, fullScreen);
        backdropBindings.add(binding);
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                updateBackdropBinding(binding));
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                updateBackdropBinding(binding);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                backdropBindings.remove(binding);
            }
        });
        updateBackdropBinding(binding);
    }

    private void updateBackdropBinding(BackdropBinding binding) {
        if (binding == null || binding.drawable == null) {
            return;
        }
        // Transparent mode menu surfaces must stay see-through so controls,
        // HUD elements, and editor toolbars remain visible behind them.
        // Cards have their own blur setting so they can stay frosted even
        // when the sidebar surface fill is transparent.
        Bitmap bitmap;
        if (binding.drawable.isCardSurface()) {
            bitmap = overlayCardBlur > 0f ? currentCardBackdropBitmap : null;
        } else {
            bitmap = overlayMenuSurfaceStyle == OVERLAY_STYLE_TRANSPARENT
                    ? null : currentBackdropBitmap;
        }
        if (bitmap == null) {
            binding.drawable.setBackdrop(null, 0f, 0f, 1f, 1f);
            return;
        }
        if (binding.fullScreen || modeMenuOverlay == null) {
            binding.drawable.setBackdrop(bitmap, 0f, 0f, 1f, 1f);
            return;
        }
        View view = binding.view;
        if (view.getWidth() <= 0 || view.getHeight() <= 0) {
            binding.drawable.setBackdrop(null, 0f, 0f, 1f, 1f);
            return;
        }
        int rootWidth = modeMenuOverlay.getWidth();
        int rootHeight = modeMenuOverlay.getHeight();
        if (rootWidth <= 0) {
            rootWidth = getResources().getDisplayMetrics().widthPixels;
        }
        if (rootHeight <= 0) {
            rootHeight = getResources().getDisplayMetrics().heightPixels;
        }
        int[] viewLocation = new int[2];
        int[] rootLocation = new int[2];
        view.getLocationInWindow(viewLocation);
        modeMenuOverlay.getLocationInWindow(rootLocation);
        float left = (viewLocation[0] - rootLocation[0]) / (float) rootWidth;
        float top = (viewLocation[1] - rootLocation[1]) / (float) rootHeight;
        float width = view.getWidth() / (float) rootWidth;
        float height = view.getHeight() / (float) rootHeight;
        binding.drawable.setBackdrop(bitmap, left, top, width, height);
    }

    private void refreshBackdropBindings() {
        ArrayList<BackdropBinding> snapshot = new ArrayList<>(backdropBindings);
        for (BackdropBinding binding : snapshot) {
            if (binding != null && binding.drawable != null
                    && binding.drawable.isCardSurface()) {
                binding.drawable.setFillColor(cardFillColor());
                binding.drawable.setStrokeColor(
                        overlayElementBorder(overlayCardStyle));
            }
            updateBackdropBinding(binding);
        }
    }

    private Drawable configInputBackground() {
        final int lineHeight = Math.max(1, dp(1));
        final int lineColor = overlayAccent | 0xFF000000;
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private int currentColor = lineColor;

            @Override
            public void draw(Canvas canvas) {
                Rect bounds = getBounds();
                if (bounds.isEmpty()) {
                    return;
                }
                paint.setColor(currentColor);
                canvas.drawRect(bounds.left, bounds.bottom - lineHeight,
                        bounds.right, bounds.bottom, paint);
            }

            @Override
            public void setAlpha(int alpha) {
                paint.setAlpha(alpha);
                invalidateSelf();
            }

            @Override
            public void setColorFilter(ColorFilter colorFilter) {
                paint.setColorFilter(colorFilter);
                invalidateSelf();
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
    }

    private void styleConfigInput(EditText input) {
        if (input == null) {
            return;
        }
        input.setBackground(configInputBackground());
        input.setTextColor(0xFFF2F4F7);
        input.setHintTextColor(0xFF8B93A1);
        input.setPadding(dp(4), dp(6), dp(4), dp(8));
    }

    private static int clampOverlayStyle(int style) {
        return Math.max(OVERLAY_STYLE_DARK, Math.min(OVERLAY_STYLE_THEME_SHADE, style));
    }

    private int accentColor(int alpha) {
        return (overlayAccent & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    private int overlayElementFill(int style, int darkColor) {
        if (style == OVERLAY_STYLE_TRANSPARENT) {
            return 0x00000000;
        }
        if (style == OVERLAY_STYLE_THEME_SHADE) {
            return accentColor(0x66);
        }
        return darkColor;
    }

    private int overlayElementBorder(int style) {
        return style == OVERLAY_STYLE_TRANSPARENT ? 0x26FFFFFF : 0x40FFFFFF;
    }

    private int overlayToggleRowFill(boolean enabled) {
        if (overlayToggleStyle == OVERLAY_STYLE_TRANSPARENT) {
            return 0x00000000;
        }
        if (overlayToggleStyle == OVERLAY_STYLE_THEME_SHADE) {
            return accentColor(enabled ? 0x99 : 0x44);
        }
        return enabled ? (overlayAccent | 0xFF000000) : 0xFF242A32;
    }

    private void applyToggleSwitchTheme(Switch toggle) {
        if (toggle == null) {
            return;
        }
        int uncheckedTrack = 0xFF3A424E;
        int checkedTrack = overlayAccent | 0xFF000000;
        if (overlayToggleStyle == OVERLAY_STYLE_TRANSPARENT) {
            uncheckedTrack = 0x33FFFFFF;
            checkedTrack = accentColor(0x99);
        } else if (overlayToggleStyle == OVERLAY_STYLE_THEME_SHADE) {
            uncheckedTrack = accentColor(0x33);
            checkedTrack = overlayAccent | 0xFF000000;
        }
        toggle.setThumbTintList(new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {0xFFFFFFFF, 0xFFB0B7C3}));
        toggle.setTrackTintList(new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {checkedTrack, uncheckedTrack}));
    }

    private void applySliderTheme(SeekBar seekBar) {
        if (seekBar == null) {
            return;
        }
        int progressColor = overlayAccent | 0xFF000000;
        int trackColor;
        int thumbColor = overlayAccent | 0xFF000000;
        if (overlaySliderStyle == OVERLAY_STYLE_TRANSPARENT) {
            progressColor = accentColor(0xAA);
            trackColor = 0x22FFFFFF;
        } else if (overlaySliderStyle == OVERLAY_STYLE_THEME_SHADE) {
            trackColor = accentColor(0x44);
        } else {
            trackColor = 0xFF3A424E;
        }
        seekBar.setProgressTintList(ColorStateList.valueOf(progressColor));
        seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(trackColor));
        seekBar.setThumbTintList(ColorStateList.valueOf(thumbColor));
    }

    private int menuOverlayColor() {
        if (overlayMenuSurfaceStyle == OVERLAY_STYLE_TRANSPARENT) {
            return 0x0015181D;
        }
        int alpha = Math.round(overlayMenuOpacity * 255f / 100f);
        alpha = Math.max(0, Math.min(255, alpha));
        int rgb = overlayMenuSurfaceStyle == OVERLAY_STYLE_THEME_SHADE
                ? (overlayAccent & 0x00FFFFFF)
                : 0x0015181D;
        return (alpha << 24) | rgb;
    }

    private int menuScrimColor() {
        float opacity = Math.max(0f, Math.min(100f, overlayMenuOpacity));
        int alpha = Math.round(opacity * 0x99 / 100f);
        alpha = Math.max(0, Math.min(0xFF, alpha));
        return alpha << 24;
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
                overlayElementFill(overlayButtonStyle, 0xFF242A32), dp(10),
                overlayElementBorder(overlayButtonStyle), dp(1)));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(v -> Toast.makeText(
                GameHostActivity.this,
                label + " - coming soon",
                Toast.LENGTH_SHORT).show());
        return button;
    }

    private void parsePluginsFromIntent(Intent launchIntent) {
        String pluginsJson = launchIntent.getStringExtra(EXTRA_PLUGINS);
        if (pluginsJson != null && !pluginsJson.trim().isEmpty()) {
            try {
                JSONArray plugins = new JSONArray(pluginsJson);
                for (int i = 0; i < plugins.length(); i++) {
                    JSONObject pluginJson = plugins.optJSONObject(i);
                    if (pluginJson == null) {
                        continue;
                    }
                    try {
                        addPluginFromJson(pluginJson);
                    } catch (Throwable error) {
                        Log.w(TAG, "Skipping invalid plugin", error);
                    }
                }
            } catch (Throwable error) {
                Log.w(TAG, "Unable to read plugins", error);
            }
        }
        if (!pluginFeatures.isEmpty()) {
            return;
        }
        // Backward compatibility with the first plugin format (labels only).
        String legacy = launchIntent.getStringExtra(EXTRA_PLUGIN_FEATURES);
        if (legacy != null && !legacy.trim().isEmpty()) {
            try {
                JSONArray labels = new JSONArray(legacy);
                if (labels.length() > 0) {
                    PluginDef plugin = new PluginDef();
                    plugin.id = "legacy";
                    plugin.name = "Plugins";
                    for (int i = 0; i < labels.length(); i++) {
                        String label = labels.optString(i, "").trim();
                        if (label.isEmpty()) {
                            continue;
                        }
                        JSONObject featureJson = new JSONObject();
                        featureJson.put("name", label);
                        PluginFeatureDef feature = parsePluginFeature(plugin, featureJson, i);
                        if (feature != null) {
                            pluginFeatures.add(feature);
                            pluginFeatureById.put(feature.key, feature);
                        }
                    }
                    pluginDefs.add(plugin);
                }
            } catch (Throwable error) {
                Log.w(TAG, "Unable to read legacy plugin features", error);
            }
        }
    }

    private void addPluginFromJson(JSONObject pluginJson) throws Exception {
        PluginDef plugin = new PluginDef();
        plugin.id = pluginJson.optString("id", "").trim();
        if (plugin.id.isEmpty()) {
            plugin.id = "plugin-" + (pluginDefs.size() + 1);
        }
        plugin.name = pluginJson.optString("name", "Plugin").trim();
        if (plugin.name.isEmpty()) {
            plugin.name = "Plugin";
        }
        plugin.script = pluginJson.optString("script", "");
        JSONArray features = pluginJson.optJSONArray("features");
        if (features == null) {
            return;
        }
        pluginDefs.add(plugin);
        for (int i = 0; i < features.length(); i++) {
            Object entry = features.opt(i);
            JSONObject featureJson;
            if (entry instanceof String) {
                featureJson = new JSONObject();
                featureJson.put("name", ((String) entry).trim());
            } else if (entry instanceof JSONObject) {
                featureJson = (JSONObject) entry;
            } else {
                continue;
            }
            PluginFeatureDef feature = parsePluginFeature(plugin, featureJson, i);
            if (feature != null) {
                pluginFeatures.add(feature);
                pluginFeatureById.put(feature.key, feature);
            }
        }
    }

    private PluginFeatureDef parsePluginFeature(PluginDef plugin, JSONObject object, int index) {
        String name = firstString(object, "name", "label", "title", "id");
        if (name.isEmpty()) {
            return null;
        }
        if (name.length() > 48) {
            name = name.substring(0, 48);
        }
        PluginFeatureDef feature = new PluginFeatureDef();
        feature.plugin = plugin;
        feature.name = name;
        feature.id = object.optString("id", "").trim();
        if (feature.id.isEmpty()) {
            feature.id = "feature-" + (index + 1);
        }
        String key = plugin.id + "::" + feature.id;
        int suffix = 1;
        while (pluginFeatureById.containsKey(key)) {
            key = plugin.id + "::" + feature.id + "-" + (++suffix);
        }
        feature.key = key;
        feature.side = object.optString("side", "").trim().toLowerCase(Locale.ROOT);
        if (!feature.side.equals("left") && !feature.side.equals("right")) {
            feature.side = "";
        }
        String type = object.optString("type",
                object.optString("mode", "")).trim().toLowerCase(Locale.ROOT);
        boolean wantsToggle = object.optBoolean("toggle", false)
                || type.equals("toggle") || type.equals("switch")
                || object.has("on") || object.has("off")
                || object.has("on_action") || object.has("off_action")
                || object.has("onAction") || object.has("offAction")
                || object.has("on_label") || object.has("off_label")
                || object.has("onLabel") || object.has("offLabel");
        if (type.equals("button") && !wantsToggle) {
            feature.toggle = false;
        } else {
            feature.toggle = wantsToggle;
        }
        feature.type = feature.toggle ? "toggle" : "button";
        feature.script = firstString(object, "script", "code", "js");
        feature.handler = firstString(object, "handler", "function", "callback", "fn");
        feature.actions = parseActionValue(firstPresent(object,
                "action", "actions", "run", "execute"));
        feature.onActions = parseActionValue(firstPresent(object,
                "on", "on_action", "onAction", "on_actions", "enable"));
        feature.offActions = parseActionValue(firstPresent(object,
                "off", "off_action", "offAction", "off_actions", "disable"));
        feature.onLabel = firstString(object,
                "on_label", "onLabel", "active_label", "activeLabel");
        feature.offLabel = firstString(object,
                "off_label", "offLabel", "inactive_label", "inactiveLabel");
        feature.placeholder = feature.actions == null
                && feature.onActions == null && feature.offActions == null
                && feature.script.trim().isEmpty()
                && feature.handler.trim().isEmpty()
                && plugin.script.trim().isEmpty();
        return feature;
    }

    private static Object firstPresent(JSONObject object, String... keys) {
        for (String key : keys) {
            if (object.has(key) && !object.isNull(key)) {
                Object value = object.opt(key);
                if (value != null && value != JSONObject.NULL) {
                    return value;
                }
            }
        }
        return null;
    }

    private static String firstString(JSONObject object, String... keys) {
        for (String key : keys) {
            Object value = object.opt(key);
            if (value instanceof String) {
                String text = ((String) value).trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return "";
    }

    private JSONArray parseActionValue(Object raw) {
        if (raw == null || raw == JSONObject.NULL) {
            return null;
        }
        try {
            if (raw instanceof JSONArray) {
                JSONArray array = (JSONArray) raw;
                return array.length() == 0 ? null : array;
            }
            JSONArray result = new JSONArray();
            if (raw instanceof JSONObject) {
                result.put(raw);
            } else if (raw instanceof String) {
                String text = ((String) raw).trim();
                if (text.isEmpty()) {
                    return null;
                }
                JSONObject action = new JSONObject();
                if (text.startsWith("js:") || text.startsWith("script:")) {
                    int split = text.indexOf(':');
                    action.put("type", "script");
                    action.put("code", text.substring(split + 1).trim());
                } else {
                    action.put("type", "toast");
                    action.put("text", text);
                }
                result.put(action);
            } else {
                return null;
            }
            return result.length() == 0 ? null : result;
        } catch (Throwable error) {
            Log.w(TAG, "Unable to parse plugin action", error);
            return null;
        }
    }

    private static String actionText(JSONObject action, String... keys) {
        for (String key : keys) {
            if (!action.has(key) || action.isNull(key)) {
                continue;
            }
            Object value = action.opt(key);
            if (value instanceof String) {
                String text = ((String) value).trim();
                if (!text.isEmpty()) {
                    return text;
                }
            } else if (value instanceof Number || value instanceof Boolean) {
                return String.valueOf(value);
            }
        }
        return "";
    }

    private static String actionType(JSONObject action) {
        return actionText(action, "type", "action", "do").toLowerCase(Locale.ROOT);
    }

    private JSONObject normalizePluginAction(Object raw) {
        if (raw instanceof JSONObject) {
            return (JSONObject) raw;
        }
        if (!(raw instanceof String)) {
            return null;
        }
        String text = ((String) raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            JSONObject action = new JSONObject();
            if (text.startsWith("js:") || text.startsWith("script:")) {
                int split = text.indexOf(':');
                action.put("type", "script");
                action.put("code", text.substring(split + 1).trim());
            } else {
                action.put("type", "toast");
                action.put("text", text);
            }
            return action;
        } catch (Throwable error) {
            return null;
        }
    }

    private View buildPluginFeatureView(final PluginFeatureDef feature) {
        if (feature.toggle) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), 0, dp(8), 0);
            row.setClickable(true);
            row.setFocusable(true);

            TextView label = new TextView(this);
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
            applyToggleSwitchTheme(toggle);
            row.addView(toggle, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            feature.labelView = label;
            feature.switchView = toggle;
            row.setOnClickListener(v -> togglePluginFeature(feature));
            applyPluginFeatureVisual(feature);
            return row;
        }
        TextView button = menuFeatureButton(feature.name);
        feature.buttonView = button;
        button.setOnClickListener(v -> {
            feature.active = true;
            triggerPluginFeature(feature, "click");
        });
        return button;
    }

    private void applyPluginFeatureVisual(PluginFeatureDef feature) {
        if (feature.toggle) {
            if (feature.switchView != null) {
                feature.switchView.setChecked(feature.active);
            }
            if (feature.labelView != null) {
                String label = feature.name;
                if (feature.active && !feature.onLabel.isEmpty()) {
                    label = feature.onLabel;
                } else if (!feature.active && !feature.offLabel.isEmpty()) {
                    label = feature.offLabel;
                }
                feature.labelView.setText(label);
                feature.labelView.setTextColor(feature.active ? 0xFFFFFFFF : 0xFFF2F4F7);
            }
            View row = feature.labelView != null ? (View) feature.labelView.getParent() : null;
            if (row != null) {
                row.setBackground(pressableBackground(
                        overlayToggleRowFill(feature.active), dp(10), 0, 0));
            }
        } else if (feature.buttonView != null) {
            feature.buttonView.setText(feature.name);
            feature.buttonView.setTextColor(feature.active ? 0xFFFFFFFF : 0xFFF2F4F7);
            if (feature.active) {
                feature.buttonView.setBackground(pressableBackground(
                        overlayButtonStyle == OVERLAY_STYLE_TRANSPARENT
                                ? 0x00000000
                                : (overlayButtonStyle == OVERLAY_STYLE_THEME_SHADE
                                        ? accentColor(0x99)
                                        : (overlayAccent | 0xFF000000)),
                        dp(10), 0, 0));
            } else {
                feature.buttonView.setBackground(pressableBackground(
                        overlayElementFill(overlayButtonStyle, 0xFF242A32), dp(10),
                        overlayElementBorder(overlayButtonStyle), dp(1)));
            }
        }
    }

    private void togglePluginFeature(PluginFeatureDef feature) {
        feature.active = !feature.active;
        applyPluginFeatureVisual(feature);
        triggerPluginFeature(feature, feature.active ? "on" : "off");
    }

    private void triggerPluginFeature(PluginFeatureDef feature, String event) {
        JSONArray actions;
        if (event.equals("on")) {
            actions = feature.onActions != null ? feature.onActions : feature.actions;
        } else if (event.equals("off")) {
            actions = feature.offActions;
        } else {
            actions = feature.actions;
        }
        if (actions != null && actions.length() > 0) {
            executePluginActions(feature, actions);
        }
        runPluginScripts(feature, event);
        if (feature.placeholder) {
            showToast(feature.name + " - coming soon");
        }
    }

    private void showToast(String message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void executePluginActions(PluginFeatureDef feature, JSONArray actions) {
        executePluginActionsFrom(feature, actions, 0L);
    }

    private void executePluginActionsFrom(PluginFeatureDef feature, JSONArray actions,
            long previousDelay) {
        if (actions == null) {
            return;
        }
        long delay = Math.max(0L, previousDelay);
        for (int i = 0; i < actions.length(); i++) {
            Object raw = actions.opt(i);
            if (raw instanceof JSONArray) {
                executePluginActionsFrom(feature, (JSONArray) raw, delay);
                continue;
            }
            JSONObject action = normalizePluginAction(raw);
            if (action == null) {
                continue;
            }
            String type = actionType(action);
            long wait = Math.max(0L, action.optLong("delay", action.optLong("wait", 0L)));
            if (type.equals("delay") || type.equals("wait") || type.equals("sleep")) {
                long ms = action.optLong("ms",
                        action.optLong("value", action.optLong("time", wait > 0 ? wait : 0L)));
                delay += Math.max(0L, ms);
                continue;
            }
            if (type.equals("sequence") || type.equals("group") || type.equals("actions")) {
                JSONArray nested = parseActionValue(firstPresent(action, "actions", "action"));
                executePluginActionsFrom(feature, nested, delay + wait);
                continue;
            }
            delay += wait;
            final long when = delay;
            final PluginFeatureDef targetFeature = feature;
            final JSONObject targetAction = action;
            if (when <= 0L) {
                performPluginAction(targetFeature, targetAction);
            } else {
                pluginHandler.postDelayed(
                        () -> performPluginAction(targetFeature, targetAction), when);
            }
        }
    }

    private void performPluginAction(PluginFeatureDef feature, JSONObject action) {
        if (feature == null || action == null) {
            return;
        }
        String type = actionType(action);
        switch (type) {
            case "toast":
            case "message":
            case "notify":
                showToast(actionText(action, "text", "message", "value", "title"));
                break;
            case "fullbright":
            case "nightvision": {
                Object raw = firstPresent(action, "enabled", "value", "state", "on");
                Boolean next = null;
                if (raw instanceof Boolean) {
                    next = (Boolean) raw;
                } else if (raw instanceof Number) {
                    next = ((Number) raw).doubleValue() != 0.0;
                } else if (raw instanceof String) {
                    String value = ((String) raw).trim().toLowerCase(Locale.ROOT);
                    if (value.equals("toggle")) {
                        next = !fullbrightEnabled;
                    } else if (value.equals("on") || value.equals("true")
                            || value.equals("enable") || value.equals("enabled")
                            || value.equals("1")) {
                        next = true;
                    } else if (value.equals("off") || value.equals("false")
                            || value.equals("disable") || value.equals("disabled")
                            || value.equals("0")) {
                        next = false;
                    }
                }
                if (next == null) {
                    next = !fullbrightEnabled;
                }
                if (setFullbrightState(next, action.optBoolean("announce", false))) {
                    if (action.optBoolean("toast", false)) {
                        showToast(fullbrightEnabled ? "Fullbright enabled"
                                : "Fullbright disabled");
                    }
                }
                break;
            }
            case "close_menu":
            case "closemenu":
            case "close":
                setModeMenuOpen(false);
                break;
            case "open_menu":
            case "openmenu":
            case "show_menu":
                setModeMenuOpen(true);
                break;
            case "open_url":
            case "openurl":
            case "url":
            case "browser":
                openPluginUrl(actionText(action, "url", "uri", "value", "text"));
                break;
            case "open_app":
            case "openapp":
            case "launch_app":
            case "launch":
                openPluginApp(actionText(action, "package", "packageName", "app", "value"));
                break;
            case "copy":
            case "clipboard":
                copyPluginText(actionText(action, "text", "message", "value"));
                break;
            case "share":
                sharePluginText(actionText(action, "text", "message", "value"));
                break;
            case "vibrate":
                vibratePlugin(action.optInt("ms", action.optInt("duration", 120)));
                break;
            case "set_label":
            case "rename":
                updateFeatureLabel(feature,
                        actionText(action, "text", "label", "name", "value"));
                break;
            case "set_toggle":
            case "set_active": {
                Object raw = firstPresent(action, "active", "enabled", "value", "state");
                boolean active = raw instanceof Boolean
                        ? (Boolean) raw
                        : actionText(action, "active", "enabled", "value", "state")
                                .equalsIgnoreCase("true");
                feature.active = active;
                applyPluginFeatureVisual(feature);
                break;
            }
            case "script":
            case "js":
            case "javascript":
            case "eval":
                runPluginScript(feature, "script",
                        actionText(action, "code", "script", "source", "value", "text"));
                break;
            case "exec":
            case "shell":
            case "command":
                runPluginShell(feature, action,
                        actionText(action, "command", "cmd", "value", "text"));
                break;
            case "http":
            case "request":
                runPluginHttpAction(feature, action);
                break;
            case "write_file":
            case "file_write":
                writePluginFileAction(feature, action);
                break;
            case "read_file":
            case "file_read":
                readPluginFileAction(feature, action);
                break;
            case "set_storage":
            case "storage_set":
                storageSet(feature.plugin.id,
                        actionText(action, "key", "name"),
                        actionText(action, "value", "text", "data"));
                break;
            case "get_storage":
            case "storage_get":
                showToast(storageGet(feature.plugin.id,
                        actionText(action, "key", "name")));
                break;
            case "log":
                Log.i("KsPlugin/" + feature.plugin.name,
                        actionText(action, "text", "message", "value"));
                break;
            case "check_texture":
            case "inspect_texture":
            case "texture_report":
            case "scan_textures":
            case "list_textures":
            case "list_packs":
            case "list_game_files":
                runPluginTextureAction(feature, action, type);
                break;
            case "handler":
            case "function":
            case "callback": {
                String handler = actionText(action, "name", "handler", "function",
                        "callback", "value");
                if (!handler.isEmpty()) {
                    runPluginCustomHandler(feature, handler, action);
                }
                break;
            }
            case "add_feature":
            case "add_function":
                try {
                    String spec = action.has("feature")
                            ? action.opt("feature").toString()
                            : actionText(action, "json", "value");
                    if (!spec.isEmpty()) {
                        addDynamicPluginFeatureFromJson(feature.plugin, spec);
                    }
                } catch (Throwable error) {
                    showToast("Plugin error: " + safeMessage(error));
                }
                break;
            case "sequence":
            case "group":
            case "actions": {
                JSONArray nested = parseActionValue(firstPresent(action, "actions", "action"));
                executePluginActionsFrom(feature, nested, 0L);
                break;
            }
            case "noop":
            case "none":
                break;
            default:
                if (!type.isEmpty()) {
                    showToast(feature.name + ": unsupported action " + type);
                }
                break;
        }
    }

    private void updateFeatureLabel(PluginFeatureDef feature, String text) {
        if (feature == null || text == null) {
            return;
        }
        String trimmed = text.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        feature.name = trimmed.length() > 48 ? trimmed.substring(0, 48) : trimmed;
        applyPluginFeatureVisual(feature);
    }

    private void openPluginUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            showToast("Plugin error: missing URL");
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url.trim()));
            startActivity(intent);
        } catch (Throwable error) {
            showToast("Could not open URL: " + safeMessage(error));
        }
    }

    private void openPluginApp(String packageName) {
        if (packageName == null || packageName.trim().isEmpty()) {
            showToast("Plugin error: missing package name");
            return;
        }
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(packageName.trim());
            if (launch == null) {
                showToast("App not found: " + packageName);
                return;
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launch);
        } catch (Throwable error) {
            showToast("Could not open app: " + safeMessage(error));
        }
    }

    private void copyPluginText(String text) {
        if (text == null) {
            return;
        }
        try {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(
                    Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("KS MCL Plugin", text));
                showToast("Copied to clipboard");
            }
        } catch (Throwable error) {
            showToast("Could not copy: " + safeMessage(error));
        }
    }

    private void sharePluginText(String text) {
        if (text == null) {
            return;
        }
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(send, "Share"));
        } catch (Throwable error) {
            showToast("Could not share: " + safeMessage(error));
        }
    }

    private void vibratePlugin(int milliseconds) {
        try {
            int duration = Math.max(10, Math.min(5000, milliseconds));
            Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null) {
                vibrator.vibrate(VibrationEffect.createOneShot(
                        duration, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Throwable ignored) {
        }
    }

    private void preloadPluginScripts() {
        for (PluginDef plugin : pluginDefs) {
            if (plugin.script.trim().isEmpty() || plugin.scriptQueued) {
                continue;
            }
            ensurePluginScriptEngine();
            PluginFeatureDef context = new PluginFeatureDef();
            context.plugin = plugin;
            context.id = "__plugin__";
            context.name = plugin.name;
            context.type = "button";
            context.active = false;
            plugin.scriptQueued = true;
            runPluginScript(context, "load", plugin.script);
        }
    }

    private void runPluginScripts(PluginFeatureDef feature, String event) {
        PluginDef plugin = feature.plugin;
        boolean hasScript = !plugin.script.trim().isEmpty()
                || !feature.script.trim().isEmpty()
                || !feature.handler.trim().isEmpty();
        if (!hasScript) {
            return;
        }
        ensurePluginScriptEngine();
        if (!plugin.script.trim().isEmpty() && !plugin.scriptQueued) {
            plugin.scriptQueued = true;
            runPluginScript(feature, "load", plugin.script);
        }
        if (!feature.script.trim().isEmpty()) {
            runPluginScript(feature, event, feature.script);
        }
        if (!plugin.script.trim().isEmpty()) {
            runPluginGlobalHandler(feature, event);
        }
        if (!feature.handler.trim().isEmpty()) {
            runPluginFeatureHandler(feature, event);
        }
    }

    private void addPluginFeatureToMenu(PluginFeatureDef feature) {
        if (modeMenuLeftList == null || modeMenuRightList == null) {
            return;
        }
        boolean useLeft;
        if (feature.side.equals("left")) {
            useLeft = true;
        } else if (feature.side.equals("right")) {
            useLeft = false;
        } else {
            useLeft = (pluginFeatures.size() & 1) == 0;
        }
        View featureView = buildPluginFeatureView(feature);
        LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        featureParams.topMargin = dp(9);
        if (useLeft) {
            if (modeMenuLeftFeatures != null) {
                modeMenuLeftFeatures.addView(featureView, featureParams);
            } else {
                modeMenuLeftList.addView(featureView, featureParams);
            }
        } else {
            modeMenuRightList.addView(featureView, featureParams);
        }
    }

    private String addDynamicPluginFeatureFromJson(PluginDef plugin, String json) {
        if (plugin == null || json == null || json.trim().isEmpty()) {
            return "";
        }
        try {
            JSONObject object = new JSONObject(json.trim());
            String featureId = object.optString("id", "").trim();
            if (featureId.isEmpty()) {
                featureId = "dynamic-" + (++dynamicFeatureCounter);
                object.put("id", featureId);
            }
            PluginFeatureDef feature = parsePluginFeature(plugin, object, pluginFeatures.size());
            if (feature == null) {
                return "";
            }
            pluginFeatures.add(feature);
            pluginFeatureById.put(feature.key, feature);
            addPluginFeatureToMenu(feature);
            return feature.id;
        } catch (Throwable error) {
            Log.w(TAG, "Unable to register dynamic plugin feature", error);
            return "";
        }
    }

    private void removeDynamicPluginFeature(PluginDef plugin, String id) {
        if (id == null || id.trim().isEmpty()) {
            return;
        }
        for (int i = pluginFeatures.size() - 1; i >= 0; i--) {
            PluginFeatureDef feature = pluginFeatures.get(i);
            if (!feature.id.equals(id.trim())) {
                continue;
            }
            if (plugin != null && feature.plugin != plugin) {
                continue;
            }
            View view = feature.toggle && feature.labelView != null
                    ? (View) feature.labelView.getParent()
                    : feature.buttonView;
            if (view != null && view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
            pluginFeatures.remove(i);
            pluginFeatureById.remove(feature.key);
            if (activeScriptFeature == feature) {
                activeScriptFeature = null;
            }
        }
    }

    private String pluginFeatureJson(PluginFeatureDef feature, String event) {
        try {
            JSONObject object = new JSONObject();
            object.put("id", feature.id);
            object.put("name", feature.name);
            object.put("plugin", feature.plugin.name);
            object.put("pluginId", feature.plugin.id);
            object.put("toggle", feature.toggle);
            object.put("active", feature.active);
            object.put("event", event);
            return object.toString();
        } catch (Throwable error) {
            return "{}";
        }
    }

    private void runPluginScript(PluginFeatureDef feature, String event, String code) {
        if (feature == null || code == null || code.trim().isEmpty()) {
            return;
        }
        ensurePluginScriptEngine();
        activeScriptFeature = feature;
        boolean active = feature.active;
        String featureJson = pluginFeatureJson(feature, event);
        String wrapper = "(function(){try{var feature=" + featureJson
                + ";var active=" + (active ? "true" : "false")
                + ";var event=" + JSONObject.quote(event)
                + ";(function(ks,feature,active,event){\n" + code
                + "\n})(window.ks||{},feature,active,event);"
                + "}catch(e){try{window.ks.toast('Plugin error: '"
                + "+(e&&e.message?e.message:e));}catch(_){}}})();";
        evaluatePluginJs(wrapper);
    }

    private void runPluginGlobalHandler(PluginFeatureDef feature, String event) {
        ensurePluginScriptEngine();
        activeScriptFeature = feature;
        String featureJson = pluginFeatureJson(feature, event);
        String call = "(function(){try{if(typeof window.onFeature==='function'){"
                + "window.onFeature(" + featureJson + ","
                + (feature.active ? "true" : "false") + ","
                + JSONObject.quote(event) + ");}}catch(e){"
                + "try{window.ks.toast('Plugin error: '"
                + "+(e&&e.message?e.message:e));}catch(_){}}})();";
        evaluatePluginJs(call);
    }

    private void runPluginFeatureHandler(PluginFeatureDef feature, String event) {
        if (feature.handler.trim().isEmpty()) {
            return;
        }
        runPluginNamedHandler(feature, feature.handler, null, event, false);
    }

    private void runPluginCustomHandler(PluginFeatureDef feature, String handler,
            JSONObject action) {
        if (feature == null || handler == null || handler.trim().isEmpty()) {
            return;
        }
        ensurePluginScriptEngine();
        if (!feature.plugin.script.trim().isEmpty() && !feature.plugin.scriptQueued) {
            feature.plugin.scriptQueued = true;
            runPluginScript(feature, "load", feature.plugin.script);
        }
        runPluginNamedHandler(feature, handler, action, "custom", true);
    }

    private void runPluginNamedHandler(PluginFeatureDef feature, String handler,
            JSONObject action, String event, boolean customAction) {
        if (feature == null || handler == null || handler.trim().isEmpty()) {
            return;
        }
        ensurePluginScriptEngine();
        activeScriptFeature = feature;
        String featureJson = pluginFeatureJson(feature, event);
        String actionJson = action == null ? "null" : action.toString();
        String call = "(function(){try{var f=" + featureJson
                + ";var a=" + actionJson
                + ";var path=" + JSONObject.quote(handler.trim())
                + ".split('.');var ctx=window;for(var i=0;i<path.length-1;i++){"
                + "ctx=ctx[path[i]];if(!ctx){return;}}"
                + "var fn=ctx[path[path.length-1]];if(typeof fn==='function'){"
                + (customAction
                    ? "fn.call(ctx,a,f," + (feature.active ? "true" : "false")
                        + ",window.ks);"
                    : "fn.call(ctx,f," + (feature.active ? "true" : "false")
                        + "," + JSONObject.quote(event) + ",window.ks);")
                + "}}catch(e){try{window.ks.toast('Plugin error: '"
                + "+(e&&e.message?e.message:e));}catch(_){}}})();";
        evaluatePluginJs(call);
    }

    @SuppressWarnings("SetJavaScriptEnabled")
    private void ensurePluginScriptEngine() {
        if (pluginWebView != null) {
            return;
        }
        WebView view = new WebView(this);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setAllowFileAccess(false);
        view.getSettings().setAllowContentAccess(false);
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        view.setAlpha(0f);
        view.setClickable(false);
        view.setFocusable(false);
        view.addJavascriptInterface(new PluginJsBridge(), "ks");
        view.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView webView, String url) {
                pluginWebViewReady = true;
                flushPendingPluginScripts();
            }
        });
        pluginWebView = view;
        try {
            addContentView(view, new ViewGroup.LayoutParams(1, 1));
        } catch (Throwable error) {
            Log.w(TAG, "Unable to attach plugin script engine", error);
        }
        view.loadDataWithBaseURL(
                "https://ksmcl.local/",
                "<!doctype html><html><head><meta charset=\"utf-8\"></head>"
                        + "<body></body></html>",
                "text/html", "utf-8", null);
        pluginHandler.postDelayed(() -> {
            if (!pluginWebViewReady && pluginWebView != null) {
                pluginWebViewReady = true;
                flushPendingPluginScripts();
            }
        }, 2500L);
    }

    private void evaluatePluginJs(String code) {
        if (code == null || code.isEmpty()) {
            return;
        }
        if (!pluginWebViewReady || pluginWebView == null) {
            pendingPluginScripts.add(code);
            return;
        }
        try {
            pluginWebView.evaluateJavascript(code, null);
        } catch (Throwable error) {
            Log.w(TAG, "Plugin script failed", error);
        }
    }

    private void flushPendingPluginScripts() {
        if (pluginWebView == null) {
            return;
        }
        while (!pendingPluginScripts.isEmpty()) {
            String code = pendingPluginScripts.poll();
            try {
                pluginWebView.evaluateJavascript(code, null);
            } catch (Throwable error) {
                Log.w(TAG, "Plugin script failed", error);
            }
        }
    }

    private void runPluginShell(PluginFeatureDef feature, JSONObject action, String command) {
        if (command == null || command.trim().isEmpty()) {
            return;
        }
        final boolean toastOutput = action.optBoolean("toast", false)
                || action.optBoolean("show", false);
        final boolean silent = action.optBoolean("silent", false);
        new Thread(() -> {
            String output = runShellCommand(command);
            if (!silent) {
                if (toastOutput || output.trim().isEmpty()) {
                    final String message = output.trim().isEmpty()
                            ? "Command finished" : limitText(output.trim(), 300);
                    runOnUiThread(() -> showToast(message));
                }
            }
        }, "ks-plugin-shell").start();
    }

    private static String runShellCommand(String command) {
        Process process = null;
        try {
            process = new ProcessBuilder("/system/bin/sh", "-c", command)
                    .redirectErrorStream(true)
                    .start();
            final Process running = process;
            final StringBuilder output = new StringBuilder();
            Thread reader = new Thread(() -> {
                try (BufferedReader input = new BufferedReader(
                        new InputStreamReader(running.getInputStream(),
                                StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = input.readLine()) != null) {
                        if (output.length() < 131072) {
                            output.append(line).append('\n');
                        }
                    }
                } catch (Throwable ignored) {
                }
            }, "ks-plugin-shell-reader");
            reader.setDaemon(true);
            reader.start();
            boolean finished = process.waitFor(8, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
            }
            reader.join(1000L);
            return output.toString();
        } catch (Throwable error) {
            return "ERROR: " + safeMessage(error);
        } finally {
            if (process != null) {
                try {
                    process.destroy();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void runPluginHttpAction(PluginFeatureDef feature, JSONObject action) {
        final String url = actionText(action, "url", "uri", "value");
        if (url.isEmpty()) {
            return;
        }
        final String method = actionText(action, "method");
        final String headers = action.has("headers") && action.opt("headers") instanceof JSONObject
                ? action.optJSONObject("headers").toString() : "";
        final String body = actionText(action, "body", "data", "text");
        final boolean toastResponse = action.optBoolean("toast", false);
        final boolean silent = action.optBoolean("silent", false);
        new Thread(() -> {
            String response = httpRequest(url, method, headers, body);
            if (!silent && toastResponse) {
                runOnUiThread(() -> showToast(limitText(response.trim(), 300)));
            }
        }, "ks-plugin-http").start();
    }

    private static String httpRequest(String urlString, String method,
            String headersJson, String body) {
        if (urlString == null || urlString.trim().isEmpty()) {
            return "ERROR: missing URL";
        }
        HttpURLConnection connection = null;
        try {
            URL url = new URL(urlString.trim());
            String scheme = url.getProtocol().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) {
                return "ERROR: only http and https URLs are allowed";
            }
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            String verb = method == null || method.trim().isEmpty()
                    ? "GET" : method.trim().toUpperCase(Locale.ROOT);
            connection.setRequestMethod(verb);
            connection.setRequestProperty("User-Agent", "KS-MCL-Plugin/1.0");
            if (headersJson != null && !headersJson.trim().isEmpty()) {
                try {
                    JSONObject headers = new JSONObject(headersJson);
                    Iterator<String> keys = headers.keys();
                    while (keys.hasNext()) {
                        String key = keys.next();
                        Object value = headers.opt(key);
                        if (value != null && value != JSONObject.NULL) {
                            connection.setRequestProperty(key, String.valueOf(value));
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            if (body != null && !body.isEmpty()
                    && !verb.equals("GET") && !verb.equals("HEAD")) {
                connection.setDoOutput(true);
                try (java.io.OutputStream out = connection.getOutputStream()) {
                    out.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400
                    ? connection.getErrorStream() : connection.getInputStream();
            if (stream == null) {
                return "";
            }
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int read;
            while ((read = stream.read(chunk)) != -1) {
                if (buffer.size() < 524288) {
                    buffer.write(chunk, 0, read);
                }
            }
            stream.close();
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable error) {
            return "ERROR: " + safeMessage(error);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private File pluginDataFile(String pluginId, String relativePath) throws IOException {
        String safePlugin = pluginId == null ? "" : pluginId.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safePlugin.isEmpty() || safePlugin.startsWith(".")) {
            safePlugin = "plugin";
        }
        File root = new File(new File(getFilesDir(), "ksmcl"), "plugins_data/" + safePlugin);
        if (!root.exists() && !root.mkdirs()) {
            throw new IOException("Could not create plugin data folder");
        }
        String relative = relativePath == null ? "" : relativePath.trim();
        if (relative.isEmpty()) {
            throw new IOException("Missing file path");
        }
        File target = new File(root, relative);
        String rootPath = root.getCanonicalPath();
        String targetPath = target.getCanonicalPath();
        if (!targetPath.equals(rootPath)
                && !targetPath.startsWith(rootPath + File.separator)) {
            throw new IOException("Invalid file path");
        }
        if (targetPath.equals(rootPath)) {
            throw new IOException("Invalid file path");
        }
        return target;
    }

    private void writePluginFileAction(PluginFeatureDef feature, JSONObject action) {
        try {
            File file = pluginDataFile(feature.plugin.id,
                    actionText(action, "path", "file", "name"));
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            String content = actionText(action, "content", "text", "data", "value");
            try (FileOutputStream out = new FileOutputStream(
                    file, action.optBoolean("append", false))) {
                out.write(content.getBytes(StandardCharsets.UTF_8));
            }
            if (action.optBoolean("toast", false)) {
                showToast("File saved");
            }
        } catch (Throwable error) {
            showToast("Plugin file error: " + safeMessage(error));
        }
    }

    private void readPluginFileAction(PluginFeatureDef feature, JSONObject action) {
        String value = readPluginFileText(feature.plugin.id,
                actionText(action, "path", "file", "name"));
        if (action.optBoolean("silent", false)) {
            return;
        }
        showToast(limitText(value, 300));
    }

    private String readPluginFileText(String pluginId, String path) {
        try {
            File file = pluginDataFile(pluginId, path);
            if (!file.isFile()) {
                return "";
            }
            return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (Throwable error) {
            return "ERROR: " + safeMessage(error);
        }
    }

    private android.content.SharedPreferences pluginPreferences(String pluginId) {
        String safePlugin = pluginId == null ? "" : pluginId.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safePlugin.isEmpty()) {
            safePlugin = "plugin";
        }
        return getSharedPreferences("ksmcl_plugin_" + safePlugin, MODE_PRIVATE);
    }

    private void storageSet(String pluginId, String key, String value) {
        if (key == null || key.isEmpty()) {
            return;
        }
        pluginPreferences(pluginId).edit().putString(key, value == null ? "" : value).apply();
    }

    private String storageGet(String pluginId, String key) {
        if (key == null || key.isEmpty()) {
            return "";
        }
        return pluginPreferences(pluginId).getString(key, "");
    }

    private static String limitText(String text, int max) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max) + "...";
    }

    private void runOnUiBlocking(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        runOnUiThread(() -> {
            try {
                action.run();
            } finally {
                latch.countDown();
            }
        });
        try {
            latch.await(2, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }


    private static void putJson(JSONObject object, String key, Object value) {
        try {
            object.put(key, value);
        } catch (Throwable ignored) {
        }
    }

    private static void putJson(JSONArray array, Object value) {
        try {
            array.put(value);
        } catch (Throwable ignored) {
        }
    }

    private static String[] packFoldersForKind(String kind) {
        String value = kind == null ? "" : kind.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("all") || value.equals("*")) {
            return new String[] {
                    "resource_packs", "development_resource_packs",
                    "behavior_packs", "development_behavior_packs",
                    "skin_packs", "minecraftWorlds", "worlds"
            };
        }
        if (value.contains("skin")) {
            return new String[] { "skin_packs" };
        }
        if (value.contains("behavior")) {
            return new String[] { "behavior_packs", "development_behavior_packs" };
        }
        if (value.contains("world")) {
            return new String[] { "minecraftWorlds", "worlds" };
        }
        if (value.contains("resource") || value.contains("texture")) {
            return new String[] { "resource_packs", "development_resource_packs" };
        }
        return new String[] { value };
    }

    private static String packKindForFolder(String folder) {
        if (folder.contains("world")) {
            return "world";
        }
        if (folder.contains("behavior")) {
            return "behavior";
        }
        if (folder.contains("skin")) {
            return "skin";
        }
        return "resource";
    }

    private List<File> contentRootsForFolders(String[] folders) {
        ArrayList<File> roots = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        ArrayList<File> bases = new ArrayList<>();
        if (gameExternalDir != null) {
            bases.add(gameExternalDir);
        }
        if (gameFilesDir != null) {
            bases.add(gameFilesDir);
        }
        for (File base : bases) {
            for (String folder : folders) {
                File[] candidates = new File[] {
                        new File(new File(new File(base, "games"), "com.mojang"), folder),
                        new File(base, folder)
                };
                for (File candidate : candidates) {
                    File absolute = candidate.getAbsoluteFile();
                    if (seen.add(absolute.getPath())) {
                        roots.add(absolute);
                    }
                }
            }
        }
        return roots;
    }

    private static boolean isTextureExtension(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".png") || lower.endsWith(".tga")
                || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                || lower.endsWith(".webp") || lower.endsWith(".bmp");
    }

    private static boolean isPackTextureFile(File file, File packRoot) {
        if (file == null || !file.isFile() || !isTextureExtension(file.getName())) {
            return false;
        }
        if (packRoot != null && file.getParentFile() != null
                && file.getParentFile().equals(packRoot)
                && file.getName().equalsIgnoreCase("pack_icon.png")) {
            return false;
        }
        return true;
    }

    private static void collectFiles(File root, List<File> out, int maxFiles,
            boolean textureOnly, boolean includeDirectories) {
        if (root == null || out == null || root == null || !root.exists()) {
            return;
        }
        ArrayDeque<File> stack = new ArrayDeque<>();
        stack.add(root);
        while (!stack.isEmpty() && out.size() < maxFiles) {
            File current = stack.removeLast();
            File[] children = current.listFiles();
            if (children == null) {
                continue;
            }
            Arrays.sort(children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (int i = children.length - 1; i >= 0 && out.size() < maxFiles; i--) {
                File child = children[i];
                String name = child.getName();
                if (name.startsWith(".")) {
                    continue;
                }
                if (child.isDirectory()) {
                    if (includeDirectories) {
                        out.add(child);
                    }
                    stack.addLast(child);
                } else if (!textureOnly || isPackTextureFile(child, root)) {
                    out.add(child);
                }
            }
        }
    }

    private static int countPackTextures(File root) {
        if (root == null || !root.isDirectory()) {
            return 0;
        }
        ArrayList<File> files = new ArrayList<>();
        collectTextureFiles(root, root, files, 5000);
        return files.size();
    }

    private static void collectTextureFiles(File dir, File packRoot,
            List<File> out, int maxFiles) {
        if (dir == null || out == null || !dir.isDirectory()) {
            return;
        }
        ArrayDeque<File> stack = new ArrayDeque<>();
        stack.add(dir);
        while (!stack.isEmpty() && out.size() < maxFiles) {
            File current = stack.removeLast();
            File[] children = current.listFiles();
            if (children == null) {
                continue;
            }
            Arrays.sort(children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (int i = children.length - 1; i >= 0 && out.size() < maxFiles; i--) {
                File child = children[i];
                String name = child.getName();
                if (name.startsWith(".")) {
                    continue;
                }
                if (child.isDirectory()) {
                    stack.addLast(child);
                } else if (isPackTextureFile(child, packRoot)) {
                    out.add(child);
                }
            }
        }
    }

    private static String manifestVersionText(Object version) {
        if (version == null || version == JSONObject.NULL) {
            return "";
        }
        if (version instanceof JSONArray) {
            JSONArray array = (JSONArray) version;
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < array.length(); i++) {
                if (i > 0) {
                    builder.append('.');
                }
                builder.append(array.optString(i, ""));
            }
            return builder.toString();
        }
        return String.valueOf(version);
    }

    private JSONObject readPackManifestInfo(File packDir, String folder, String kind) {
        JSONObject info = new JSONObject();
        putJson(info, "id", folder);
        putJson(info, "folder", folder);
        putJson(info, "kind", kind);
        putJson(info, "name", folder);
        putJson(info, "path", packDir.getAbsolutePath());
        putJson(info, "uuid", "");
        putJson(info, "version", "");
        putJson(info, "manifest_valid", false);
        putJson(info, "manifest_file", "");
        putJson(info, "manifest_error", "");
        try {
            File manifest = new File(packDir, "pack_manifest.json");
            if (!manifest.isFile()) {
                manifest = new File(packDir, "manifest.json");
            }
            if (manifest.isFile()) {
                putJson(info, "manifest_file", manifest.getName());
                String raw = new String(Files.readAllBytes(manifest.toPath()),
                        StandardCharsets.UTF_8);
                JSONObject root = new JSONObject(raw);
                JSONObject header = root.optJSONObject("header");
                if (header == null) {
                    header = root;
                }
                String name = header.optString("name", "").trim();
                String uuid = header.optString("uuid", "").trim();
                String version = manifestVersionText(header.opt("version"));
                if (!name.isEmpty()) {
                    putJson(info, "name", name);
                }
                putJson(info, "uuid", uuid);
                putJson(info, "version", version);
                boolean valid = !header.optString("name", "").trim().isEmpty()
                        || !header.optString("uuid", "").trim().isEmpty()
                        || header.has("version");
                putJson(info, "manifest_valid", valid);
                if (!valid) {
                    putJson(info, "manifest_error", "manifest header is empty");
                }
            } else if (!kind.equals("world")) {
                putJson(info, "manifest_error", "pack_manifest.json not found");
            }
            File icon = new File(packDir, "pack_icon.png");
            if (!icon.isFile()) {
                icon = new File(packDir, "world_icon.jpeg");
            }
            if (!icon.isFile()) {
                icon = new File(packDir, "world_icon.jpg");
            }
            if (!icon.isFile()) {
                icon = new File(packDir, "world_icon.png");
            }
            putJson(info, "has_icon", icon.isFile());
            putJson(info, "icon", icon.isFile() ? icon.getName() : "");
            putJson(info, "texture_count", countPackTextures(packDir));
            if (kind.equals("world")) {
                File level = new File(packDir, "levelname.txt");
                if (level.isFile()) {
                    try {
                        String levelName = new String(Files.readAllBytes(level.toPath()),
                                StandardCharsets.UTF_8).trim();
                        if (!levelName.isEmpty()) {
                            putJson(info, "name", levelName);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable error) {
            putJson(info, "manifest_error", safeMessage(error));
        }
        return info;
    }

    private static final class ContentPackRef {
        File dir;
        String folder;
        String kind;
        String name;
        String uuid;
    }

    private List<ContentPackRef> findPackRefs(String kind, String filter) {
        String wanted = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        ArrayList<ContentPackRef> refs = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        String[] folders = packFoldersForKind(kind);
        for (File root : contentRootsForFolders(folders)) {
            if (!root.isDirectory()) {
                continue;
            }
            File[] children = root.listFiles();
            if (children == null) {
                continue;
            }
            Arrays.sort(children, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            for (File child : children) {
                if (child == null || !child.isDirectory() || child.getName().startsWith(".")) {
                    continue;
                }
                String canonical;
                try {
                    canonical = child.getCanonicalPath();
                } catch (Throwable error) {
                    canonical = child.getAbsolutePath();
                }
                if (!seen.add(canonical)) {
                    continue;
                }
                String folder = child.getName();
                String packKind = packKindForFolder(root.getName());
                String[] folderParts = root.getPath().split(java.util.regex.Pattern.quote(File.separator));
                if (folderParts.length > 0) {
                    packKind = packKindForFolder(folderParts[folderParts.length - 1]);
                }
                JSONObject info = readPackManifestInfo(child, folder, packKind);
                String name = info.optString("name", folder);
                String uuid = info.optString("uuid", "");
                if (!wanted.isEmpty() && !wanted.equals("all") && !wanted.equals("*")) {
                    boolean matches = folder.toLowerCase(Locale.ROOT).contains(wanted)
                            || name.toLowerCase(Locale.ROOT).contains(wanted)
                            || uuid.toLowerCase(Locale.ROOT).contains(wanted)
                            || child.getAbsolutePath().toLowerCase(Locale.ROOT).contains(wanted);
                    if (!matches) {
                        continue;
                    }
                }
                ContentPackRef ref = new ContentPackRef();
                ref.dir = child;
                ref.folder = folder;
                ref.kind = packKind;
                ref.name = name;
                ref.uuid = uuid;
                refs.add(ref);
            }
        }
        return refs;
    }

    private String listPacksJson(String kind) {
        JSONArray result = new JSONArray();
        try {
            for (ContentPackRef ref : findPackRefs(kind, null)) {
                putJson(result, readPackManifestInfo(ref.dir, ref.folder, ref.kind));
            }
        } catch (Throwable error) {
            JSONObject errorObject = new JSONObject();
            putJson(errorObject, "error", safeMessage(error));
            return errorObject.toString();
        }
        return result.toString();
    }

    private JSONObject inspectTextureFile(File file, String relativePath) {
        JSONObject result = new JSONObject();
        putJson(result, "path", relativePath);
        putJson(result, "file", file != null ? file.getName() : "");
        putJson(result, "valid", false);
        putJson(result, "width", 0);
        putJson(result, "height", 0);
        putJson(result, "bitDepth", 0);
        putJson(result, "colorType", -1);
        putJson(result, "hasAlpha", false);
        putJson(result, "format", "");
        putJson(result, "size", 0L);
        putJson(result, "sha256", "");
        putJson(result, "error", "");
        if (file == null || !file.isFile()) {
            putJson(result, "error", "Texture file not found");
            return result;
        }
        try {
            long size = file.length();
            putJson(result, "size", size);
            if (size > 64L * 1024L * 1024L) {
                putJson(result, "error", "Texture is too large to inspect (over 64 MB)");
                return result;
            }
            byte[] bytes = Files.readAllBytes(file.toPath());
            String extension = "";
            int dot = file.getName().lastIndexOf('.');
            if (dot >= 0) {
                extension = file.getName().substring(dot + 1).toUpperCase(Locale.ROOT);
            }
            putJson(result, "format", extension);
            putJson(result, "sha256", sha256Hex(bytes));
            boolean png = bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50
                    && bytes[2] == 0x4E && bytes[3] == 0x47
                    && bytes[4] == 0x0D && bytes[5] == 0x0A
                    && bytes[6] == 0x1A && bytes[7] == 0x0A;
            if (png) {
                inspectPngBytes(bytes, result);
                return result;
            }
            if (bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8) {
                putJson(result, "format", "JPEG");
            } else if (bytes.length >= 12
                    && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
                putJson(result, "format", "WEBP");
            } else if (bytes.length >= 2 && bytes[0] == 'B' && bytes[1] == 'M') {
                putJson(result, "format", "BMP");
            }
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            int width = options.outWidth;
            int height = options.outHeight;
            if ((width <= 0 || height <= 0)
                    && (extension.equals("TGA") || result.optString("format").equals("TGA"))
                    && bytes.length >= 18) {
                width = (bytes[12] & 0xFF) | ((bytes[13] & 0xFF) << 8);
                height = (bytes[14] & 0xFF) | ((bytes[15] & 0xFF) << 8);
                int bits = bytes[16] & 0xFF;
                putJson(result, "bitDepth", bits);
                putJson(result, "hasAlpha", bits == 32 || bits == 16);
                putJson(result, "format", "TGA");
            }
            putJson(result, "width", Math.max(0, width));
            putJson(result, "height", Math.max(0, height));
            if (width > 0 && height > 0) {
                putJson(result, "valid", true);
            } else {
                putJson(result, "error", "Unable to decode texture dimensions");
            }
        } catch (Throwable error) {
            putJson(result, "error", safeMessage(error));
            putJson(result, "valid", false);
        }
        return result;
    }

    private void inspectPngBytes(byte[] bytes, JSONObject result) {
        int position = 8;
        boolean sawHeader = false;
        boolean sawData = false;
        boolean sawEnd = false;
        boolean valid = true;
        String firstError = "";
        int chunkCount = 0;
        while (position + 12 <= bytes.length) {
            long lengthLong = ((bytes[position] & 0xFFL) << 24)
                    | ((bytes[position + 1] & 0xFFL) << 16)
                    | ((bytes[position + 2] & 0xFFL) << 8)
                    | (bytes[position + 3] & 0xFFL);
            if (lengthLong < 0 || lengthLong > 64L * 1024L * 1024L
                    || position + 12L + lengthLong > bytes.length) {
                if (firstError.isEmpty()) {
                    firstError = "Truncated PNG chunk";
                }
                valid = false;
                break;
            }
            int length = (int) lengthLong;
            String type = new String(bytes, position + 4, 4, StandardCharsets.US_ASCII);
            int dataStart = position + 8;
            CRC32 crc = new CRC32();
            crc.update(bytes, position + 4, 4 + length);
            int storedCrcPosition = dataStart + length;
            long storedCrc = ((bytes[storedCrcPosition] & 0xFFL) << 24)
                    | ((bytes[storedCrcPosition + 1] & 0xFFL) << 16)
                    | ((bytes[storedCrcPosition + 2] & 0xFFL) << 8)
                    | (bytes[storedCrcPosition + 3] & 0xFFL);
            if (crc.getValue() != storedCrc) {
                if (firstError.isEmpty()) {
                    firstError = "CRC mismatch in " + type + " chunk";
                }
                valid = false;
            }
            chunkCount++;
            if (type.equals("IHDR")) {
                sawHeader = true;
                if (length >= 13) {
                    int width = ((bytes[dataStart] & 0xFF) << 24)
                            | ((bytes[dataStart + 1] & 0xFF) << 16)
                            | ((bytes[dataStart + 2] & 0xFF) << 8)
                            | (bytes[dataStart + 3] & 0xFF);
                    int height = ((bytes[dataStart + 4] & 0xFF) << 24)
                            | ((bytes[dataStart + 5] & 0xFF) << 16)
                            | ((bytes[dataStart + 6] & 0xFF) << 8)
                            | (bytes[dataStart + 7] & 0xFF);
                    int bitDepth = bytes[dataStart + 8] & 0xFF;
                    int colorType = bytes[dataStart + 9] & 0xFF;
                    int interlace = bytes[dataStart + 12] & 0xFF;
                    putJson(result, "width", Math.max(0, width));
                    putJson(result, "height", Math.max(0, height));
                    putJson(result, "bitDepth", bitDepth);
                    putJson(result, "colorType", colorType);
                    putJson(result, "interlace", interlace);
                    putJson(result, "hasAlpha", colorType == 4 || colorType == 6);
                    if (width <= 0 || height <= 0) {
                        if (firstError.isEmpty()) {
                            firstError = "Invalid PNG dimensions";
                        }
                        valid = false;
                    }
                    if (bitDepth != 1 && bitDepth != 2 && bitDepth != 4
                            && bitDepth != 8 && bitDepth != 16) {
                        if (firstError.isEmpty()) {
                            firstError = "Invalid PNG bit depth";
                        }
                        valid = false;
                    }
                    if (colorType != 0 && colorType != 2 && colorType != 3
                            && colorType != 4 && colorType != 6) {
                        if (firstError.isEmpty()) {
                            firstError = "Invalid PNG color type";
                        }
                        valid = false;
                    }
                } else {
                    if (firstError.isEmpty()) {
                        firstError = "Invalid PNG IHDR length";
                    }
                    valid = false;
                }
            } else if (type.equals("tRNS")) {
                putJson(result, "hasAlpha", true);
            } else if (type.equals("IDAT")) {
                sawData = true;
            } else if (type.equals("IEND")) {
                sawEnd = true;
            }
            position = storedCrcPosition + 4;
            if (sawEnd) {
                break;
            }
        }
        putJson(result, "chunkCount", chunkCount);
        putJson(result, "format", "PNG");
        if (!sawHeader) {
            if (firstError.isEmpty()) {
                firstError = "Missing PNG IHDR chunk";
            }
            valid = false;
        }
        if (!sawData) {
            if (firstError.isEmpty()) {
                firstError = "Missing PNG IDAT chunk";
            }
            valid = false;
        }
        if (!sawEnd) {
            if (firstError.isEmpty()) {
                firstError = "Missing PNG IEND chunk";
            }
            valid = false;
        }
        putJson(result, "valid", valid && result.optInt("width", 0) > 0
                && result.optInt("height", 0) > 0);
        if (!firstError.isEmpty()) {
            putJson(result, "error", firstError);
        } else if (!valid) {
            putJson(result, "error", "Invalid PNG texture");
        }
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                builder.append(String.format(Locale.ROOT, "%02x", value & 0xFF));
            }
            return builder.toString();
        } catch (Throwable error) {
            return "";
        }
    }

    private static boolean matchesPathFilter(String path, String filter) {
        if (filter == null || filter.trim().isEmpty() || filter.trim().equals("*")) {
            return true;
        }
        String value = filter.trim().replace('\\', '/');
        String target = path.replace('\\', '/');
        if (!value.contains("*") && !value.contains("?")) {
            return target.toLowerCase(Locale.ROOT).contains(value.toLowerCase(Locale.ROOT));
        }
        StringBuilder regex = new StringBuilder("^");
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '*') {
                regex.append(".*");
            } else if (ch == '?') {
                regex.append('.');
            } else {
                regex.append(java.util.regex.Pattern.quote(String.valueOf(ch)));
            }
        }
        regex.append('$');
        try {
            return java.util.regex.Pattern.compile(regex.toString(),
                    java.util.regex.Pattern.CASE_INSENSITIVE).matcher(target).matches();
        } catch (Throwable error) {
            return target.toLowerCase(Locale.ROOT).contains(value.toLowerCase(Locale.ROOT));
        }
    }

    private String listTexturesJson(String packFilter, String pathFilter) {
        JSONArray result = new JSONArray();
        try {
            List<ContentPackRef> refs = findPackRefs("all", packFilter);
            int emitted = 0;
            for (ContentPackRef ref : refs) {
                ArrayList<File> files = new ArrayList<>();
                collectTextureFiles(ref.dir, ref.dir, files, 5000);
                for (File file : files) {
                    if (emitted >= 3000) {
                        break;
                    }
                    String relative = ref.dir.toPath().relativize(file.toPath())
                            .toString().replace('\\', '/');
                    if (!matchesPathFilter(relative, pathFilter)) {
                        continue;
                    }
                    JSONObject detail = inspectTextureFile(file, relative);
                    putJson(detail, "pack", ref.folder);
                    putJson(detail, "packName", ref.name);
                    putJson(detail, "packPath", ref.dir.getAbsolutePath());
                    putJson(result, detail);
                    emitted++;
                }
                if (emitted >= 3000) {
                    break;
                }
            }
        } catch (Throwable error) {
            JSONObject errorObject = new JSONObject();
            putJson(errorObject, "error", safeMessage(error));
            return errorObject.toString();
        }
        return result.toString();
    }

    private String checkTextureJson(String packFilter, String pathFilter) {
        JSONObject errorObject = new JSONObject();
        try {
            if (pathFilter == null || pathFilter.trim().isEmpty()) {
                putJson(errorObject, "error", "Missing texture path");
                return errorObject.toString();
            }
            String wantedPath = pathFilter.trim().replace('\\', '/');
            List<ContentPackRef> refs = findPackRefs("all", packFilter);
            if (refs.isEmpty()) {
                putJson(errorObject, "error", "Texture pack not found");
                return errorObject.toString();
            }
            for (ContentPackRef ref : refs) {
                File direct = new File(ref.dir, wantedPath);
                String rootPath = ref.dir.getCanonicalPath();
                String targetPath = direct.getCanonicalPath();
                if (!targetPath.startsWith(rootPath + File.separator)) {
                    continue;
                }
                if (direct.isFile()) {
                    String relative = ref.dir.toPath().relativize(direct.toPath())
                            .toString().replace('\\', '/');
                    JSONObject detail = inspectTextureFile(direct, relative);
                    putJson(detail, "pack", ref.folder);
                    putJson(detail, "packName", ref.name);
                    putJson(detail, "packPath", ref.dir.getAbsolutePath());
                    return detail.toString();
                }
                ArrayList<File> files = new ArrayList<>();
                collectTextureFiles(ref.dir, ref.dir, files, 5000);
                for (File file : files) {
                    String relative = ref.dir.toPath().relativize(file.toPath())
                            .toString().replace('\\', '/');
                    if (matchesPathFilter(relative, wantedPath)) {
                        JSONObject detail = inspectTextureFile(file, relative);
                        putJson(detail, "pack", ref.folder);
                        putJson(detail, "packName", ref.name);
                        putJson(detail, "packPath", ref.dir.getAbsolutePath());
                        return detail.toString();
                    }
                }
            }
            putJson(errorObject, "error", "Texture not found: " + wantedPath);
            return errorObject.toString();
        } catch (Throwable error) {
            putJson(errorObject, "error", safeMessage(error));
            return errorObject.toString();
        }
    }

    private JSONObject textureReportForPack(ContentPackRef ref, boolean includeDetails,
            int detailLimit) {
        JSONObject report = readPackManifestInfo(ref.dir, ref.folder, ref.kind);
        JSONArray textures = new JSONArray();
        JSONArray invalid = new JSONArray();
        JSONObject formats = new JSONObject();
        JSONObject resolutions = new JSONObject();
        int total = 0;
        int valid = 0;
        int invalidCount = 0;
        long totalBytes = 0L;
        boolean truncated = false;
        try {
            ArrayList<File> files = new ArrayList<>();
            collectTextureFiles(ref.dir, ref.dir, files, 5001);
            if (files.size() > 5000) {
                truncated = true;
                files = new ArrayList<>(files.subList(0, 5000));
            }
            for (File file : files) {
                String relative = ref.dir.toPath().relativize(file.toPath())
                        .toString().replace('\\', '/');
                JSONObject detail = inspectTextureFile(file, relative);
                total++;
                totalBytes += detail.optLong("size", 0L);
                if (detail.optBoolean("valid", false)) {
                    valid++;
                } else {
                    invalidCount++;
                    if (invalid.length() < 100) {
                        JSONObject issue = new JSONObject();
                        putJson(issue, "path", relative);
                        putJson(issue, "error", detail.optString("error", "Invalid texture"));
                        putJson(issue, "size", detail.optLong("size", 0L));
                        putJson(invalid, issue);
                    }
                }
                String format = detail.optString("format", "UNKNOWN");
                putJson(formats, format, formats.optInt(format, 0) + 1);
                int width = detail.optInt("width", 0);
                int height = detail.optInt("height", 0);
                if (width > 0 && height > 0) {
                    String resolution = width + "x" + height;
                    putJson(resolutions, resolution, resolutions.optInt(resolution, 0) + 1);
                }
                if (includeDetails && textures.length() < detailLimit) {
                    putJson(textures, detail);
                }
            }
        } catch (Throwable error) {
            putJson(report, "scan_error", safeMessage(error));
        }
        putJson(report, "texture_count", total);
        putJson(report, "valid_textures", valid);
        putJson(report, "invalid_textures", invalidCount);
        putJson(report, "total_bytes", totalBytes);
        putJson(report, "formats", formats);
        putJson(report, "resolutions", resolutions);
        putJson(report, "invalid", invalid);
        putJson(report, "truncated", truncated);
        if (includeDetails) {
            putJson(report, "textures", textures);
            putJson(report, "textures_truncated", total > textures.length());
        }
        return report;
    }

    private String textureReportJson(String packFilter, boolean includeDetails) {
        try {
            List<ContentPackRef> refs = findPackRefs("all", packFilter);
            if (refs.isEmpty()) {
                JSONObject errorObject = new JSONObject();
                putJson(errorObject, "error", "Pack not found");
                if (packFilter != null) {
                    putJson(errorObject, "filter", packFilter);
                }
                return errorObject.toString();
            }
            if (refs.size() == 1) {
                return textureReportForPack(refs.get(0), includeDetails, 300).toString();
            }
            JSONObject aggregate = new JSONObject();
            JSONArray packs = new JSONArray();
            int totalTextures = 0;
            int totalInvalid = 0;
            int totalValid = 0;
            for (ContentPackRef ref : refs) {
                JSONObject report = textureReportForPack(ref, includeDetails, 100);
                putJson(packs, report);
                totalTextures += report.optInt("texture_count", 0);
                totalInvalid += report.optInt("invalid_textures", 0);
                totalValid += report.optInt("valid_textures", 0);
            }
            putJson(aggregate, "pack_count", refs.size());
            putJson(aggregate, "texture_count", totalTextures);
            putJson(aggregate, "valid_textures", totalValid);
            putJson(aggregate, "invalid_textures", totalInvalid);
            putJson(aggregate, "packs", packs);
            return aggregate.toString();
        } catch (Throwable error) {
            JSONObject errorObject = new JSONObject();
            putJson(errorObject, "error", safeMessage(error));
            return errorObject.toString();
        }
    }

    private void runPluginTextureAction(PluginFeatureDef feature, JSONObject action,
            String type) {
        final String pack = actionText(action, "pack", "packId", "packName", "value");
        final String path = actionText(action, "path", "texture", "file", "name");
        final boolean silent = action.optBoolean("silent", false);
        final boolean forceToast = action.optBoolean("toast", false);
        final String actionType = type;
        new Thread(() -> {
            String result;
            if (actionType.equals("check_texture") || actionType.equals("inspect_texture")) {
                result = checkTextureJson(pack, path);
                JSONObject parsed = null;
                try {
                    parsed = new JSONObject(result);
                } catch (Throwable ignored) {
                }
                if (parsed != null) {
                    if (parsed.optBoolean("valid", false)) {
                        result = parsed.optString("path", path) + " - OK "
                                + parsed.optInt("width", 0) + "x"
                                + parsed.optInt("height", 0) + " "
                                + parsed.optString("format", "")
                                + " (" + parsed.optLong("size", 0L) + " bytes)";
                    } else if (parsed.has("error")) {
                        result = "Texture check: " + parsed.optString("error");
                    }
                }
            } else if (actionType.equals("texture_report")
                    || actionType.equals("scan_textures")) {
                result = textureReportJson(pack, false);
                try {
                    JSONObject parsed = new JSONObject(result);
                    result = "Textures: " + parsed.optInt("texture_count", 0)
                            + " total, " + parsed.optInt("valid_textures", 0)
                            + " valid, " + parsed.optInt("invalid_textures", 0)
                            + " invalid";
                } catch (Throwable ignored) {
                }
            } else if (actionType.equals("list_textures")) {
                result = "Found textures: "
                        + countTexturesInResult(listTexturesJson(pack, path));
            } else if (actionType.equals("list_packs")) {
                result = "Found packs: " + countTexturesInResult(listPacksJson(pack));
            } else {
                result = listGameFilesJson(path);
                result = "Found game files: " + countTexturesInResult(result);
            }
            if (!silent && (forceToast || !action.optBoolean("label", false))) {
                final String message = limitText(result, 400);
                runOnUiThread(() -> showToast(message));
            }
        }, "ks-plugin-texture").start();
    }

    private static int countTexturesInResult(String json) {
        try {
            JSONArray array = new JSONArray(json);
            return array.length();
        } catch (Throwable error) {
            return 0;
        }
    }

    private String listGameFilesJson(String filter) {
        JSONArray result = new JSONArray();
        try {
            ArrayList<File> bases = new ArrayList<>();
            if (gameFilesDir != null) {
                bases.add(gameFilesDir);
            }
            if (gameExternalDir != null) {
                bases.add(gameExternalDir);
            }
            int emitted = 0;
            for (File base : bases) {
                if (base == null || !base.isDirectory()) {
                    continue;
                }
                ArrayList<File> files = new ArrayList<>();
                collectFiles(base, files, 4000, false, true);
                for (File file : files) {
                    if (emitted >= 3000) {
                        break;
                    }
                    String relative = base.toPath().relativize(file.toPath())
                            .toString().replace('\\', '/');
                    if (!matchesPathFilter(relative, filter)) {
                        continue;
                    }
                    JSONObject item = new JSONObject();
                    putJson(item, "root", base == gameFilesDir ? "files" : "external");
                    putJson(item, "path", relative);
                    putJson(item, "directory", file.isDirectory());
                    putJson(item, "size", file.isFile() ? file.length() : 0L);
                    putJson(result, item);
                    emitted++;
                }
            }
        } catch (Throwable error) {
            JSONObject errorObject = new JSONObject();
            putJson(errorObject, "error", safeMessage(error));
            return errorObject.toString();
        }
        return result.toString();
    }

    private String pluginGamePathsJson() {
        JSONObject result = new JSONObject();
        try {
            putJson(result, "version", versionName);
            putJson(result, "files", gameFilesDir == null ? "" : gameFilesDir.getAbsolutePath());
            putJson(result, "external", gameExternalDir == null
                    ? "" : gameExternalDir.getAbsolutePath());
            putJson(result, "data", gameDataDir == null ? "" : gameDataDir.getAbsolutePath());
            putJson(result, "cache", gameCacheDir == null ? "" : gameCacheDir.getAbsolutePath());
            putJson(result, "root", getFilesDir().getAbsolutePath());
        } catch (Throwable error) {
            putJson(result, "error", safeMessage(error));
        }
        return result.toString();
    }

    private final class PluginJsBridge {
        private PluginFeatureDef currentFeature() {
            return activeScriptFeature;
        }

        @JavascriptInterface
        public void toast(final String text) {
            runOnUiThread(() -> showToast(text));
        }

        @JavascriptInterface
        public void message(final String text) {
            toast(text);
        }

        @JavascriptInterface
        public void fullbright(final boolean enabled) {
            runOnUiThread(() -> setFullbrightState(enabled, false));
        }

        @JavascriptInterface
        public void toggleFullbright() {
            runOnUiThread(() -> setFullbrightState(!fullbrightEnabled, false));
        }

        @JavascriptInterface
        public void closeMenu() {
            runOnUiThread(() -> setModeMenuOpen(false));
        }

        @JavascriptInterface
        public void openMenu() {
            runOnUiThread(() -> setModeMenuOpen(true));
        }

        @JavascriptInterface
        public void openUrl(final String url) {
            runOnUiThread(() -> openPluginUrl(url));
        }

        @JavascriptInterface
        public void openApp(final String packageName) {
            runOnUiThread(() -> openPluginApp(packageName));
        }

        @JavascriptInterface
        public void copy(final String text) {
            runOnUiThread(() -> copyPluginText(text));
        }

        @JavascriptInterface
        public void share(final String text) {
            runOnUiThread(() -> sharePluginText(text));
        }

        @JavascriptInterface
        public void vibrate(final int milliseconds) {
            runOnUiThread(() -> vibratePlugin(milliseconds));
        }

        @JavascriptInterface
        public void setLabel(final String text) {
            final PluginFeatureDef feature = currentFeature();
            if (feature == null) {
                return;
            }
            runOnUiThread(() -> updateFeatureLabel(feature, text));
        }

        @JavascriptInterface
        public void setToggle(final boolean active) {
            final PluginFeatureDef feature = currentFeature();
            if (feature == null) {
                return;
            }
            runOnUiThread(() -> {
                feature.active = active;
                applyPluginFeatureVisual(feature);
            });
        }

        @JavascriptInterface
        public void runAction(final String json) {
            final PluginFeatureDef feature = currentFeature();
            if (json == null || json.trim().isEmpty()) {
                return;
            }
            runOnUiThread(() -> {
                JSONObject action = parseJsonAction(json);
                if (action != null) {
                    performPluginAction(feature, action);
                }
            });
        }

        @JavascriptInterface
        public void runActions(final String json) {
            final PluginFeatureDef feature = currentFeature();
            if (json == null || json.trim().isEmpty()) {
                return;
            }
            runOnUiThread(() -> {
                JSONArray actions = parseJsonActions(json);
                if (actions != null) {
                    executePluginActions(feature, actions);
                }
            });
        }

        @JavascriptInterface
        public void eval(final String code) {
            final PluginFeatureDef feature = currentFeature();
            if (feature == null || code == null) {
                return;
            }
            runOnUiThread(() -> runPluginScript(feature, "eval", code));
        }

        @JavascriptInterface
        public String exec(final String command) {
            return runShellCommand(command);
        }

        @JavascriptInterface
        public String shell(final String command) {
            return exec(command);
        }

        @JavascriptInterface
        public String http(final String url, final String method,
                final String headersJson, final String body) {
            return httpRequest(url, method, headersJson, body);
        }

        @JavascriptInterface
        public String storageGet(final String key) {
            PluginFeatureDef feature = currentFeature();
            return feature == null ? "" : GameHostActivity.this.storageGet(
                    feature.plugin.id, key);
        }

        @JavascriptInterface
        public void storageSet(final String key, final String value) {
            PluginFeatureDef feature = currentFeature();
            if (feature != null) {
                GameHostActivity.this.storageSet(feature.plugin.id, key, value);
            }
        }

        @JavascriptInterface
        public String readFile(final String path) {
            PluginFeatureDef feature = currentFeature();
            return feature == null ? "" : readPluginFileText(feature.plugin.id, path);
        }

        @JavascriptInterface
        public boolean writeFile(final String path, final String content) {
            PluginFeatureDef feature = currentFeature();
            if (feature == null) {
                return false;
            }
            try {
                File file = pluginDataFile(feature.plugin.id, path);
                File parent = file.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }
                try (FileOutputStream out = new FileOutputStream(file, false)) {
                    out.write((content == null ? "" : content)
                            .getBytes(StandardCharsets.UTF_8));
                }
                return true;
            } catch (Throwable error) {
                return false;
            }
        }

        @JavascriptInterface
        public String listPacks(final String kind) {
            return listPacksJson(kind);
        }

        @JavascriptInterface
        public String listResourcePacks() {
            return listPacksJson("resource");
        }

        @JavascriptInterface
        public String listBehaviorPacks() {
            return listPacksJson("behavior");
        }

        @JavascriptInterface
        public String listTextures(final String pack, final String filter) {
            return listTexturesJson(pack, filter);
        }

        @JavascriptInterface
        public String checkTexture(final String pack, final String path) {
            return checkTextureJson(pack, path);
        }

        @JavascriptInterface
        public String textureCheck(final String pack, final String path) {
            return checkTextureJson(pack, path);
        }

        @JavascriptInterface
        public String textureReport(final String pack) {
            return textureReportJson(pack, true);
        }

        @JavascriptInterface
        public String scanTextures(final String pack) {
            return textureReportJson(pack, true);
        }

        @JavascriptInterface
        public String listGameFiles(final String filter) {
            return listGameFilesJson(filter);
        }

        @JavascriptInterface
        public String getGamePaths() {
            return pluginGamePathsJson();
        }

        @JavascriptInterface
        public String addFeature(final String json) {
            final PluginFeatureDef context = currentFeature();
            if (context == null || json == null || json.trim().isEmpty()) {
                return "";
            }
            try {
                JSONObject object = new JSONObject(json.trim());
                String featureId = object.optString("id", "").trim();
                if (featureId.isEmpty()) {
                    synchronized (GameHostActivity.this) {
                        featureId = "dynamic-" + (++dynamicFeatureCounter);
                    }
                    object.put("id", featureId);
                }
                final String featureJson = object.toString();
                final PluginDef plugin = context.plugin;
                runOnUiThread(() -> addDynamicPluginFeatureFromJson(plugin, featureJson));
                return featureId;
            } catch (Throwable error) {
                return "";
            }
        }

        @JavascriptInterface
        public String addFunction(String json) {
            return addFeature(json);
        }

        @JavascriptInterface
        public void removeFeature(final String id) {
            final PluginFeatureDef context = currentFeature();
            if (context == null) {
                return;
            }
            final PluginDef plugin = context.plugin;
            runOnUiThread(() -> removeDynamicPluginFeature(plugin, id));
        }

        @JavascriptInterface
        public String listFeatures() {
            final JSONArray result = new JSONArray();
            runOnUiBlocking(() -> {
                try {
                    for (PluginFeatureDef feature : pluginFeatures) {
                        JSONObject item = new JSONObject();
                        item.put("id", feature.id);
                        item.put("name", feature.name);
                        item.put("pluginId", feature.plugin.id);
                        item.put("plugin", feature.plugin.name);
                        item.put("side", feature.side);
                        item.put("type", feature.type);
                        item.put("toggle", feature.toggle);
                        item.put("active", feature.active);
                        result.put(item);
                    }
                } catch (Throwable ignored) {
                }
            });
            return result.toString();
        }

        @JavascriptInterface
        public String getPluginId() {
            PluginFeatureDef feature = currentFeature();
            return feature == null ? "" : feature.plugin.id;
        }

        @JavascriptInterface
        public String getFeatureId() {
            PluginFeatureDef feature = currentFeature();
            return feature == null ? "" : feature.id;
        }

        @JavascriptInterface
        public void log(final String message) {
            Log.i("KsPluginJS", message == null ? "" : message);
        }
    }

    private JSONObject parseJsonAction(String json) {
        try {
            String text = json.trim();
            if (text.startsWith("{")) {
                return new JSONObject(text);
            }
            return normalizePluginAction(text);
        } catch (Throwable error) {
            return null;
        }
    }

    private JSONArray parseJsonActions(String json) {
        try {
            String text = json.trim();
            if (text.startsWith("[")) {
                return new JSONArray(text);
            }
            JSONObject action = parseJsonAction(text);
            if (action == null) {
                return null;
            }
            JSONArray actions = new JSONArray();
            actions.put(action);
            return actions;
        } catch (Throwable error) {
            return null;
        }
    }


    private File controlStoreFile() {
        return new File(new File(getApplicationContext().getFilesDir(), "ksmcl"),
                "controls.json");
    }

    private ControlPreset findControlPreset(String name) {
        if (name == null) {
            return null;
        }
        for (ControlPreset preset : controlPresets) {
            if (preset.name.equalsIgnoreCase(name.trim())) {
                return preset;
            }
        }
        return null;
    }

    private static ControlItem defaultControlItem(String id, String type, String label,
            String keyName, int keyCode, float x, float y, float width, float height) {
        ControlItem item = new ControlItem();
        item.id = id;
        item.type = type;
        item.label = label;
        item.keyName = keyName;
        item.keyCode = keyCode;
        if (keyCode != 0) {
            item.keys.add(new ControlKeyBinding(keyName, keyCode, 0));
        }
        item.x = x;
        item.y = y;
        item.width = width;
        item.height = height;
        item.actionModes = CONTROL_ACTION_SINGLE;
        item.clickDurationMs = 100;
        return item;
    }

    private static void populateDefaultControls(ControlPreset preset) {
        if (preset == null) {
            return;
        }
        preset.items.clear();
        preset.items.add(defaultControlItem(
                "default-joystick", "joystick", "Joystick", "WASD", 0,
                0.04f, 0.66f, 112f, 112f));
        preset.items.add(defaultControlItem(
                "default-jump", "button", "Jump", "Space", KeyEvent.KEYCODE_SPACE,
                0.93f, 0.72f, 72f, 48f));
        preset.items.add(defaultControlItem(
                "default-sneak", "button", "Sneak", "Shift", KeyEvent.KEYCODE_SHIFT_LEFT,
                0.80f, 0.83f, 78f, 46f));
        preset.items.add(defaultControlItem(
                "default-sprint", "button", "Sprint", "Ctrl", KeyEvent.KEYCODE_CTRL_LEFT,
                0.94f, 0.55f, 72f, 46f));
        preset.items.add(defaultControlItem(
                "default-attack", "button", "Attack", "Mouse Left", CONTROL_MOUSE_LEFT,
                0.84f, 0.67f, 72f, 46f));
        preset.items.add(defaultControlItem(
                "default-use", "button", "Use / Place", "Mouse Right", CONTROL_MOUSE_RIGHT,
                0.73f, 0.76f, 78f, 46f));
        preset.items.add(defaultControlItem(
                "default-pick", "button", "Pick Block", "Mouse Middle", CONTROL_MOUSE_MIDDLE,
                0.89f, 0.42f, 82f, 44f));
        preset.items.add(defaultControlItem(
                "default-inventory", "button", "Inventory", "E", KeyEvent.KEYCODE_E,
                0.73f, 0.03f, 80f, 42f));
        preset.items.add(defaultControlItem(
                "default-chat", "button", "Chat", "T", KeyEvent.KEYCODE_T,
                0.84f, 0.03f, 66f, 42f));
        preset.items.add(defaultControlItem(
                "default-emote", "button", "Emote", "B", KeyEvent.KEYCODE_B,
                0.64f, 0.03f, 66f, 42f));
        preset.items.add(defaultControlItem(
                "default-pause", "button", "Pause", "Esc", KeyEvent.KEYCODE_ESCAPE,
                0.94f, 0.03f, 68f, 42f));
        applyDefaultControlVisibility(preset);
    }

    private static boolean isAlwaysVisibleDefaultControl(String id) {
        return "default-inventory".equals(id)
                || "default-chat".equals(id)
                || "default-pause".equals(id);
    }

    private static void applyDefaultControlVisibility(ControlPreset preset) {
        if (preset == null) {
            return;
        }
        for (ControlItem item : preset.items) {
            if (item == null || item.id == null || !item.id.startsWith("default-")) {
                continue;
            }
            boolean always = isAlwaysVisibleDefaultControl(item.id);
            item.showInGame = true;
            item.showOutGame = always;
        }
    }

    private ControlItem parseControlItemJson(JSONObject itemJson) {
        if (itemJson == null) {
            return null;
        }
        ControlItem item = new ControlItem();
        item.id = itemJson.optString("id", "ctrl-" + (++controlIdCounter));
        String type = itemJson.optString("type", "button")
                .trim().toLowerCase(Locale.ROOT);
        item.type = type.equals("joystick") ? "joystick" : "button";
        String loadedLabel = itemJson.optString("label",
                item.type.equals("joystick") ? "Joystick" : "Button");
        if (loadedLabel == null || loadedLabel.trim().isEmpty()) {
            loadedLabel = item.type.equals("joystick")
                    ? "Joystick" : "Button";
        }
        item.label = loadedLabel;
        item.keyName = itemJson.optString("keyName", "Unassigned").trim();
        if (item.keyName.isEmpty()) {
            item.keyName = "Unassigned";
        }
        item.keyCode = itemJson.optInt("keyCode", 0);
        JSONArray keysJson = itemJson.optJSONArray("keys");
        if (keysJson != null) {
            for (int k = 0; k < keysJson.length(); k++) {
                JSONObject keyJson = keysJson.optJSONObject(k);
                if (keyJson == null) {
                    continue;
                }
                int code = keyJson.optInt("keyCode", 0);
                if (code == 0) {
                    continue;
                }
                String keyLabel = keyJson.optString("keyName", "");
                if (keyLabel == null || keyLabel.trim().isEmpty()) {
                    keyLabel = keyControlLabel(code);
                }
                item.keys.add(new ControlKeyBinding(
                        keyLabel, code, keyJson.optInt("delayMs", 0)));
            }
        } else if (item.keyCode != 0) {
            item.keys.add(new ControlKeyBinding(item.keyName, item.keyCode, 0));
        }
        syncLegacyControlKey(item);
        item.x = clamp01((float) itemJson.optDouble("x", 0.35));
        item.y = clamp01((float) itemJson.optDouble("y", 0.35));
        item.backgroundColor = (int) itemJson.optLong("backgroundColor", 0xDD242A32L);
        item.textColor = (int) itemJson.optLong("textColor", 0xFFFFFFFFL);
        item.borderColor = (int) itemJson.optLong("borderColor", 0x99FFFFFFL);
        item.blur = clampRange((float) itemJson.optDouble("blur", 0.0), 0f, 40f);
        item.opacity = clampRange((float) itemJson.optDouble("opacity", 100.0), 0f, 100f);
        item.cornerRadius = clampRange((float) itemJson.optDouble("cornerRadius", 10.0),
                0f, 60f);
        item.borderSides = itemJson.optInt("borderSides", CONTROL_BORDER_ALL)
                & CONTROL_BORDER_ALL;
        float defaultWidth = item.type.equals("joystick") ? 92f : 78f;
        float defaultHeight = item.type.equals("joystick") ? 92f : 52f;
        item.width = clampRange((float) itemJson.optDouble("width", defaultWidth),
                40f, 240f);
        item.height = clampRange((float) itemJson.optDouble("height", defaultHeight),
                32f, 160f);
        float defaultBallSize = clampRange(
                Math.round(Math.min(item.width, item.height) * 0.43f), 12f, 120f);
        boolean legacyJoystick = item.type.equals("joystick")
                && !itemJson.has("ballWidth") && !itemJson.has("ballHeight");
        item.ballWidth = clampRange((float) itemJson.optDouble(
                "ballWidth", defaultBallSize), 12f, 120f);
        item.ballHeight = clampRange((float) itemJson.optDouble(
                "ballHeight", defaultBallSize), 12f, 120f);
        item.ballRadius = clampRange((float) itemJson.optDouble("ballRadius",
                Math.min(item.ballWidth, item.ballHeight) * 0.5f), 0f, 60f);
        if (legacyJoystick) {
            item.cornerRadius = clampRange(
                    Math.max(item.cornerRadius, Math.min(item.width, item.height) * 0.5f),
                    0f, 60f);
        }
        if (itemJson.has("actionModes")) {
            item.actionModes = normalizeControlActionModes(
                    itemJson.optInt("actionModes", CONTROL_ACTION_SINGLE));
        } else {
            item.actionModes = normalizeControlActionModes(
                    legacyActionModeMask(itemJson.optString("actionMode", "single")));
        }
        item.clickDurationMs = Math.max(10, Math.min(5000,
                itemJson.optInt("clickDurationMs", 100)));
        item.showInGame = itemJson.optBoolean("showInGame", true);
        item.showOutGame = itemJson.optBoolean("showOutGame", true);
        return item;
    }

    private ControlPreset parseControlPresetJson(JSONObject presetJson, String fallbackName) {
        if (presetJson == null) {
            return null;
        }
        ControlPreset preset = new ControlPreset();
        String name = presetJson.optString("name", "").trim();
        if (name.isEmpty() && fallbackName != null) {
            name = fallbackName.trim();
        }
        preset.name = name;
        JSONArray controls = presetJson.optJSONArray("controls");
        if (controls != null) {
            for (int j = 0; j < controls.length(); j++) {
                ControlItem item = parseControlItemJson(controls.optJSONObject(j));
                if (item != null) {
                    preset.items.add(item);
                }
            }
        }
        return preset;
    }

    private String uniqueControlPresetName(String desired) {
        String base = desired == null ? "" : desired.trim();
        if (base.isEmpty()) {
            base = "Imported";
        }
        if (findControlPreset(base) == null) {
            return base;
        }
        int index = 2;
        while (findControlPreset(base + " (" + index + ")") != null) {
            index++;
        }
        return base + " (" + index + ")";
    }

    private void loadControlPresets() {
        controlPresets.clear();
        String selectedName = "Default";
        int storedVersion = 0;
        File file = controlStoreFile();
        if (file.isFile()) {
            try {
                String raw = new String(Files.readAllBytes(file.toPath()),
                        StandardCharsets.UTF_8);
                JSONObject root = new JSONObject(raw);
                storedVersion = root.optInt("version", 1);
                selectedName = root.optString("selected", "Default");
                JSONArray presets = root.optJSONArray("presets");
                if (presets != null) {
                    for (int i = 0; i < presets.length(); i++) {
                        JSONObject presetJson = presets.optJSONObject(i);
                        if (presetJson == null) {
                            continue;
                        }
                        String name = presetJson.optString("name", "").trim();
                        if (name.isEmpty() || findControlPreset(name) != null) {
                            continue;
                        }
                        ControlPreset preset = parseControlPresetJson(presetJson, name);
                        if (preset != null && !preset.name.isEmpty()) {
                            controlPresets.add(preset);
                        }
                    }
                }
            } catch (Throwable error) {
                Log.w(TAG, "Unable to load control presets", error);
            }
        }
        ControlPreset defaultPreset = findControlPreset("Default");
        if (defaultPreset == null) {
            defaultPreset = new ControlPreset();
            defaultPreset.name = "Default";
            controlPresets.add(0, defaultPreset);
        }
        boolean seededDefaults = false;
        if (defaultPreset.items.isEmpty() && (storedVersion < 2 || !file.isFile())) {
            populateDefaultControls(defaultPreset);
            seededDefaults = true;
        }
        boolean migratedDefaults = false;
        if (storedVersion < 3) {
            applyDefaultControlVisibility(defaultPreset);
            migratedDefaults = true;
        }
        ControlPreset selected = findControlPreset(selectedName);
        activeControlPreset = selected != null ? selected : defaultPreset;
        updateControlDropdownLabel();
        if (seededDefaults || migratedDefaults) {
            saveControlPresets(false);
        }
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static float clampRange(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int normalizeControlActionModes(int modes) {
        int value = modes & CONTROL_ACTION_ALL;
        if ((value & CONTROL_ACTION_AUTO) != 0) {
            return CONTROL_ACTION_AUTO;
        }
        if ((value & CONTROL_ACTION_SINGLE) != 0) {
            return CONTROL_ACTION_SINGLE;
        }
        return value == 0 ? CONTROL_ACTION_SINGLE : value;
    }

    private static int legacyActionModeMask(String raw) {
        if (raw == null) {
            return CONTROL_ACTION_SINGLE;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if ("click".equals(value) || "clicking".equals(value)) {
            return CONTROL_ACTION_CLICK;
        }
        if ("double".equals(value) || "doubleclick".equals(value)
                || "double_click".equals(value) || "double click".equals(value)) {
            return CONTROL_ACTION_DOUBLE;
        }
        if ("hold".equals(value)) {
            return CONTROL_ACTION_HOLD;
        }
        if ("auto".equals(value) || "normal".equals(value)
                || "adaptive".equals(value) || "smart".equals(value)
                || "same".equals(value)) {
            return CONTROL_ACTION_AUTO;
        }
        return CONTROL_ACTION_SINGLE;
    }

    private JSONObject controlItemToJson(ControlItem item) throws Exception {
        JSONObject itemJson = new JSONObject();
        itemJson.put("id", item.id);
        itemJson.put("type", item.type);
        itemJson.put("label", item.label);
        itemJson.put("keyName", item.keyName);
        itemJson.put("keyCode", item.keyCode);
        JSONArray keysArray = new JSONArray();
        for (ControlKeyBinding binding : item.keys) {
            if (binding == null || binding.keyCode == 0) {
                continue;
            }
            JSONObject keyJson = new JSONObject();
            keyJson.put("keyName", binding.label);
            keyJson.put("keyCode", binding.keyCode);
            keyJson.put("delayMs", Math.max(0, Math.min(10000, binding.delayMs)));
            keysArray.put(keyJson);
        }
        itemJson.put("keys", keysArray);
        itemJson.put("x", item.x);
        itemJson.put("y", item.y);
        itemJson.put("backgroundColor", item.backgroundColor);
        itemJson.put("textColor", item.textColor);
        itemJson.put("borderColor", item.borderColor);
        itemJson.put("blur", item.blur);
        itemJson.put("opacity", item.opacity);
        itemJson.put("cornerRadius", item.cornerRadius);
        itemJson.put("ballWidth", item.ballWidth);
        itemJson.put("ballHeight", item.ballHeight);
        itemJson.put("ballRadius", item.ballRadius);
        itemJson.put("borderSides", item.borderSides);
        itemJson.put("width", item.width);
        itemJson.put("height", item.height);
        itemJson.put("actionModes", normalizeControlActionModes(item.actionModes));
        itemJson.put("clickDurationMs", Math.max(10, Math.min(5000, item.clickDurationMs)));
        itemJson.put("showInGame", item.showInGame);
        itemJson.put("showOutGame", item.showOutGame);
        return itemJson;
    }

    private JSONObject controlPresetToJson(ControlPreset preset) throws Exception {
        JSONObject presetJson = new JSONObject();
        presetJson.put("name", preset.name);
        JSONArray controls = new JSONArray();
        for (ControlItem item : preset.items) {
            controls.put(controlItemToJson(item));
        }
        presetJson.put("controls", controls);
        return presetJson;
    }

    private boolean saveControlPresets(boolean announce) {
        if (activeControlPreset == null) {
            loadControlPresets();
        }
        try {
            JSONObject root = new JSONObject();
            root.put("version", 4);
            root.put("selected", activeControlPreset != null
                    ? activeControlPreset.name : "Default");
            JSONArray presets = new JSONArray();
            for (ControlPreset preset : controlPresets) {
                presets.put(controlPresetToJson(preset));
            }
            root.put("presets", presets);
            File file = controlStoreFile();
            File parent = file.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
            if (announce) {
                showToast("Control saved");
            }
            return true;
        } catch (Throwable error) {
            Log.w(TAG, "Unable to save control presets", error);
            if (announce) {
                showToast("Unable to save control");
            }
            return false;
        }
    }

    private void deleteControlPreset(ControlPreset preset) {
        if (preset == null || controlPresets.size() <= 1) {
            showToast("At least one control preset is required");
            return;
        }
        boolean wasActive = preset == activeControlPreset;
        if (!controlPresets.remove(preset)) {
            return;
        }
        if (wasActive) {
            activeControlPreset = controlPresets.get(0);
            updateControlDropdownLabel();
            renderControlOverlay();
        }
        saveControlPresets(false);
        rebuildControlDropdown();
        if (controlDropdownOpen && controlDropdownContainer != null) {
            int targetHeight = Math.min(
                    Math.max(1, controlPresets.size()) * dp(40) + dp(8), dp(216));
            ViewGroup.LayoutParams params = controlDropdownContainer.getLayoutParams();
            params.height = targetHeight;
            controlDropdownContainer.setLayoutParams(params);
        }
        showToast("Deleted control: " + preset.name);
    }

    private void downloadControlPreset(ControlPreset preset) {
        if (preset == null) {
            return;
        }
        String json;
        String fileName;
        try {
            JSONObject root = new JSONObject();
            root.put("type", "ksmcl-control-preset");
            root.put("version", 4);
            root.put("name", preset.name);
            root.put("controls", controlPresetToJson(preset).getJSONArray("controls"));
            json = root.toString(2);
            String safeName = preset.name.replaceAll("[^A-Za-z0-9._-]+", "_");
            if (safeName.isEmpty()) {
                safeName = "control";
            }
            fileName = "ksmcl-control-" + safeName + ".json";
        } catch (Throwable error) {
            Log.w(TAG, "Unable to export control preset", error);
            showToast("Unable to download control");
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Uri uri = null;
            try {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                values.put(MediaStore.Downloads.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/KS-MCL");
                uri = getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    throw new IOException("Unable to create download file");
                }
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    if (out == null) {
                        throw new IOException("Unable to open download file");
                    }
                    out.write(json.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
                showToast("Downloaded " + fileName + " to Downloads/KS-MCL");
            } catch (Throwable error) {
                Log.w(TAG, "Unable to save control download", error);
                if (uri != null) {
                    try {
                        getContentResolver().delete(uri, null, null);
                    } catch (Throwable ignored) {
                    }
                }
                showToast("Unable to download control");
            }
        } else {
            pendingExportControlJson = json;
            pendingExportControlName = fileName;
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, fileName);
            try {
                startActivityForResult(intent, REQUEST_EXPORT_CONTROL_PRESET);
            } catch (Throwable error) {
                pendingExportControlJson = null;
                pendingExportControlName = null;
                Log.w(TAG, "Unable to open export picker", error);
                showToast("Unable to download control");
            }
        }
    }

    private void importControlPresetFromFile() {
        setControlDropdownOpen(false);
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/json", "text/plain", "application/octet-stream"
        });
        try {
            startActivityForResult(intent, REQUEST_IMPORT_CONTROL_PRESET);
        } catch (Throwable error) {
            Log.w(TAG, "Unable to open control import picker", error);
            showToast("Unable to open file picker");
        }
    }

    private String readTextFromUri(Uri uri) throws Exception {
        if (uri == null) {
            throw new IOException("No file selected");
        }
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Unable to open file");
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private void handleControlPresetImport(Uri uri) {
        try {
            String raw = readTextFromUri(uri).trim();
            if (raw.isEmpty()) {
                showToast("Selected file is empty");
                return;
            }
            ArrayList<ControlPreset> imported = new ArrayList<>();
            if (raw.startsWith("[")) {
                JSONArray array = new JSONArray(raw);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject object = array.optJSONObject(i);
                    if (object == null) {
                        continue;
                    }
                    if (object.has("controls") || object.has("presets")) {
                        ControlPreset preset = parseControlPresetJson(object, "Imported");
                        if (preset != null && !preset.items.isEmpty()) {
                            imported.add(preset);
                        }
                    } else {
                        ControlItem item = parseControlItemJson(object);
                        if (item != null) {
                            ControlPreset preset = new ControlPreset();
                            preset.name = "Imported";
                            preset.items.add(item);
                            imported.add(preset);
                        }
                    }
                }
            } else {
                JSONObject root = new JSONObject(raw);
                JSONArray presets = root.optJSONArray("presets");
                if (presets != null) {
                    for (int i = 0; i < presets.length(); i++) {
                        ControlPreset preset = parseControlPresetJson(
                                presets.optJSONObject(i), "Imported");
                        if (preset != null && !preset.items.isEmpty()) {
                            imported.add(preset);
                        }
                    }
                } else if (root.has("controls")) {
                    ControlPreset preset = parseControlPresetJson(root, "Imported");
                    if (preset != null) {
                        imported.add(preset);
                    }
                } else {
                    ControlItem item = parseControlItemJson(root);
                    if (item != null) {
                        ControlPreset preset = new ControlPreset();
                        preset.name = "Imported";
                        preset.items.add(item);
                        imported.add(preset);
                    }
                }
            }
            if (imported.isEmpty()) {
                showToast("No control preset found in file");
                return;
            }
            ControlPreset last = null;
            for (ControlPreset preset : imported) {
                preset.name = uniqueControlPresetName(preset.name);
                controlPresets.add(preset);
                last = preset;
            }
            if (last != null) {
                activeControlPreset = last;
            }
            updateControlDropdownLabel();
            renderControlOverlay();
            saveControlPresets(false);
            if (controlDropdownOpen) {
                rebuildControlDropdown();
            }
            showToast(imported.size() == 1
                    ? "Imported control: " + last.name
                    : "Imported " + imported.size() + " controls");
        } catch (Throwable error) {
            Log.w(TAG, "Unable to import control preset", error);
            showToast("Unable to import control file");
        }
    }

    private void updateControlDropdownLabel() {
        if (controlDropdownLabel == null) {
            return;
        }
        String name = activeControlPreset == null ? "Default" : activeControlPreset.name;
        controlDropdownLabel.setText(name + "  \u25BE");
    }

    private TextView menuActionButton(String label, View.OnClickListener listener) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextColor(0xFFF2F4F7);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setSingleLine(true);
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setBackground(pressableBackground(
                overlayElementFill(overlayButtonStyle, 0xFF242A32), dp(10),
                overlayElementBorder(overlayButtonStyle), dp(1)));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(listener);
        return button;
    }

    private TextView dangerActionButton(String label, View.OnClickListener listener) {
        TextView button = menuActionButton(label, listener);
        button.setTextColor(0xFFFF6B6B);
        button.setBackground(pressableBackground(
                0x33FF4D4D, dp(10), 0x99FF6B6B, dp(1)));
        return button;
    }

    private ImageView menuIconButton(int drawableRes, String description,
            View.OnClickListener listener) {
        ImageView button = new ImageView(this);
        button.setImageResource(drawableRes);
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        button.setPadding(dp(10), dp(10), dp(10), dp(10));
        button.setBackground(pressableBackground(
                overlayElementFill(overlayButtonStyle, 0xFF242A32), dp(10),
                overlayElementBorder(overlayButtonStyle), dp(1)));
        button.setContentDescription(description);
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(listener);
        return button;
    }

    private ImageView menuSvgIconButton(String svgName, String description,
            int sizeDp, boolean enabled, View.OnClickListener listener) {
        ImageView button = new ImageView(this);
        String markup = getBuiltInControlSvgMarkup(svgName);
        SvgVector vector = getSvgVector(markup);
        int tint = enabled ? 0xFFF2F4F7 : 0x88F2F4F7;
        if (vector != null) {
            button.setImageDrawable(new SvgDrawable(vector, tint));
        }
        button.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int padding = Math.max(4, Math.round(sizeDp * 0.24f));
        button.setPadding(dp(padding), dp(padding), dp(padding), dp(padding));
        button.setBackground(pressableBackground(
                overlayElementFill(overlayButtonStyle, 0xFF242A32),
                dp(Math.max(6, sizeDp / 4)),
                enabled ? overlayElementBorder(overlayButtonStyle) : 0,
                enabled ? dp(1) : 0));
        button.setContentDescription(description);
        button.setEnabled(enabled);
        button.setClickable(enabled);
        button.setFocusable(enabled);
        if (enabled) {
            button.setOnClickListener(listener);
        } else {
            button.setAlpha(0.38f);
        }
        return button;
    }

    private ControlItem copyControlItem(ControlItem item) {
        if (item == null) {
            return null;
        }
        ControlItem cloned = new ControlItem();
        cloned.id = "ctrl-" + System.currentTimeMillis()
                + "-" + (++controlIdCounter);
        cloned.type = item.type;
        cloned.label = item.label;
        cloned.keyName = item.keyName;
        cloned.keyCode = item.keyCode;
        for (ControlKeyBinding binding : item.keys) {
            if (binding == null) {
                continue;
            }
            cloned.keys.add(new ControlKeyBinding(
                    binding.label, binding.keyCode, binding.delayMs));
        }
        cloned.x = item.x;
        cloned.y = item.y;
        cloned.backgroundColor = item.backgroundColor;
        cloned.textColor = item.textColor;
        cloned.borderColor = item.borderColor;
        cloned.blur = item.blur;
        cloned.opacity = item.opacity;
        cloned.cornerRadius = item.cornerRadius;
        cloned.ballWidth = item.ballWidth;
        cloned.ballHeight = item.ballHeight;
        cloned.ballRadius = item.ballRadius;
        cloned.borderSides = item.borderSides;
        cloned.width = item.width;
        cloned.height = item.height;
        cloned.actionModes = item.actionModes;
        cloned.clickDurationMs = item.clickDurationMs;
        cloned.showInGame = item.showInGame;
        cloned.showOutGame = item.showOutGame;
        return cloned;
    }

    private void cloneControlItem(ControlItem source) {
        if (source == null || activeControlPreset == null) {
            return;
        }
        ControlItem cloned = copyControlItem(source);
        if (cloned == null) {
            return;
        }
        cloned.x = clamp01(source.x + 0.04f);
        cloned.y = clamp01(source.y + 0.04f);
        activeControlPreset.items.add(cloned);
        renderControlOverlay();
        saveControlPresets(false);
        showToast("Cloned " + plainControlLabel(source.label,
                "joystick".equals(source.type) ? "Joystick" : "Button"));
    }

    private LinearLayout buildControlPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.TOP);

        TextView label = new TextView(this);
        label.setText("Select Control");
        label.setTextColor(0xFFB0B7C3);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        panel.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        controlDropdownLabel = new TextView(this);
        controlDropdownLabel.setText("Default  \u25BE");
        controlDropdownLabel.setTextColor(0xFFF2F4F7);
        controlDropdownLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        controlDropdownLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        controlDropdownLabel.setGravity(Gravity.CENTER_VERTICAL);
        controlDropdownLabel.setSingleLine(true);
        controlDropdownLabel.setPadding(dp(12), 0, dp(12), 0);
        controlDropdownLabel.setBackground(pressableBackground(
                overlayElementFill(overlayDropdownStyle, 0xFF242A32), dp(10),
                overlayElementBorder(overlayDropdownStyle), dp(1)));
        controlDropdownLabel.setClickable(true);
        controlDropdownLabel.setFocusable(true);
        controlDropdownLabel.setOnClickListener(v -> showControlPresetMenu());

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(controlDropdownLabel, new LinearLayout.LayoutParams(
                0, dp(42), 1f));

        ImageView edit = menuIconButton(R.drawable.ic_edit, "Edit",
                v -> openControlEditor());
        LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(
                dp(42), dp(42));
        editParams.leftMargin = dp(8);
        row.addView(edit, editParams);

        ImageView create = menuIconButton(R.drawable.ic_add, "Create control",
                v -> promptNewControlPreset());
        LinearLayout.LayoutParams createParams = new LinearLayout.LayoutParams(
                dp(42), dp(42));
        createParams.leftMargin = dp(6);
        row.addView(create, createParams);

        ImageView importButton = menuSvgIconButton("import", "Import control",
                42, true, v -> importControlPresetFromFile());
        LinearLayout.LayoutParams importParams = new LinearLayout.LayoutParams(
                dp(42), dp(42));
        importParams.leftMargin = dp(6);
        row.addView(importButton, importParams);

        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(6);
        panel.addView(row, rowParams);

        controlDropdownContainer = new ScrollView(this);
        controlDropdownContainer.setFillViewport(false);
        controlDropdownContainer.setVerticalScrollBarEnabled(false);
        controlDropdownContainer.setOverScrollMode(View.OVER_SCROLL_NEVER);
        controlDropdownContainer.setBackground(roundedBackground(
                overlayElementFill(overlayDropdownStyle, 0xFF171C23), dp(10),
                overlayElementBorder(overlayDropdownStyle), dp(1)));
        controlDropdownContainer.setVisibility(View.GONE);

        controlDropdownList = new LinearLayout(this);
        controlDropdownList.setOrientation(LinearLayout.VERTICAL);
        controlDropdownList.setPadding(dp(4), dp(4), dp(4), dp(4));
        controlDropdownContainer.addView(controlDropdownList,
                new ScrollView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams dropdownListParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0);
        dropdownListParams.topMargin = dp(6);
        panel.addView(controlDropdownContainer, dropdownListParams);

        TextView tapLabel = new TextView(this);
        tapLabel.setText("Screen Tap");
        tapLabel.setTextColor(0xFFB0B7C3);
        tapLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tapLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams tapLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tapLabelParams.topMargin = dp(16);
        panel.addView(tapLabel, tapLabelParams);

        LinearLayout tapRow = new LinearLayout(this);
        tapRow.setOrientation(LinearLayout.HORIZONTAL);
        tapRow.setGravity(Gravity.CENTER_VERTICAL);
        String[] tapLabels = {"Left", "Right", "None"};
        int[] tapValues = {SCREEN_TAP_LEFT, SCREEN_TAP_RIGHT, SCREEN_TAP_NONE};
        TextView[] tapChips = new TextView[tapLabels.length];
        for (int i = 0; i < tapLabels.length; i++) {
            final int value = tapValues[i];
            TextView chip = createConfigChip(tapLabels[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            chip.setPadding(dp(4), 0, dp(4), 0);
            chip.setOnClickListener(v -> setScreenTapAction(value));
            tapChips[i] = chip;
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    0, dp(38), 1f);
            if (i > 0) {
                chipParams.leftMargin = dp(6);
            }
            tapRow.addView(chip, chipParams);
        }
        screenTapLeftChip = tapChips[0];
        screenTapRightChip = tapChips[1];
        screenTapNoneChip = tapChips[2];
        LinearLayout.LayoutParams tapRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tapRowParams.topMargin = dp(6);
        panel.addView(tapRow, tapRowParams);

        TextView tapHint = new TextView(this);
        tapHint.setText("Mouse click sent when tapping the game screen. "
                + "Drag still looks around.");
        tapHint.setTextColor(0xFF8B93A1);
        tapHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout.LayoutParams tapHintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tapHintParams.topMargin = dp(4);
        panel.addView(tapHint, tapHintParams);
        updateScreenTapChips();
        return panel;
    }

    private void loadScreenTapSetting() {
        int saved = getSharedPreferences("ksmcl_controls", MODE_PRIVATE)
                .getInt("screen_tap_action", SCREEN_TAP_LEFT);
        if (saved != SCREEN_TAP_NONE && saved != SCREEN_TAP_LEFT
                && saved != SCREEN_TAP_RIGHT) {
            saved = SCREEN_TAP_LEFT;
        }
        screenTapAction = saved;
    }

    private void setScreenTapAction(int action) {
        if (action != SCREEN_TAP_NONE && action != SCREEN_TAP_LEFT
                && action != SCREEN_TAP_RIGHT) {
            return;
        }
        screenTapAction = action;
        getSharedPreferences("ksmcl_controls", MODE_PRIVATE).edit()
                .putInt("screen_tap_action", action).apply();
        updateScreenTapChips();
        showToast("Screen tap: " + (action == SCREEN_TAP_LEFT ? "Left"
                : action == SCREEN_TAP_RIGHT ? "Right" : "None"));
    }

    private void updateScreenTapChips() {
        styleConfigChip(screenTapLeftChip, screenTapAction == SCREEN_TAP_LEFT);
        styleConfigChip(screenTapRightChip, screenTapAction == SCREEN_TAP_RIGHT);
        styleConfigChip(screenTapNoneChip, screenTapAction == SCREEN_TAP_NONE);
    }

    private int screenTapMouseButton() {
        if (screenTapAction == SCREEN_TAP_RIGHT) {
            return MotionEvent.BUTTON_SECONDARY;
        }
        if (screenTapAction == SCREEN_TAP_LEFT) {
            return MotionEvent.BUTTON_PRIMARY;
        }
        return 0;
    }

    private void initHudItems() {
        if (!hudItems.isEmpty()) {
            return;
        }
        addHudItem("fps", "FPS Counter", 0.02f, 0.04f);
        addHudItem("cpu", "CPU", 0.02f, 0.10f);
        addHudItem("gpu", "GPU", 0.02f, 0.16f);
        addHudItem("ram", "RAM", 0.02f, 0.22f);
        addHudItem("inventory", "Inventory HUD", 0.18f, 0.34f);
        loadHudConfig();
    }

    private void addHudItem(String id, String label, float x, float y) {
        HudItem item = new HudItem();
        item.id = id;
        item.label = label;
        item.x = x;
        item.y = y;
        hudItems.add(item);
    }

    private HudItem findHudItem(String id) {
        for (HudItem item : hudItems) {
            if (item.id.equals(id)) {
                return item;
            }
        }
        return null;
    }

    private void loadHudConfig() {
        android.content.SharedPreferences prefs =
                getSharedPreferences("ksmcl_hud", MODE_PRIVATE);
        for (HudItem item : hudItems) {
            item.enabled = prefs.getBoolean("enabled_" + item.id, false);
            item.x = clamp01(prefs.getFloat("x_" + item.id, item.x));
            item.y = clamp01(prefs.getFloat("y_" + item.id, item.y));
            item.backgroundColor = prefs.getInt("bg_" + item.id,
                    item.backgroundColor);
            item.textColor = prefs.getInt("text_" + item.id, item.textColor);
            item.borderColor = prefs.getInt("border_" + item.id,
                    item.borderColor);
            item.blur = clampRange(prefs.getFloat("blur_" + item.id,
                    0f), 0f, 40f);
            item.opacity = clampRange(prefs.getFloat("opacity_" + item.id,
                    100f), 0f, 100f);
            item.cornerRadius = clampRange(prefs.getFloat("radius_" + item.id,
                    item.cornerRadius), 0f, 60f);
            item.borderSides = prefs.getInt("sides_" + item.id,
                    item.borderSides) & CONTROL_BORDER_ALL;
            item.slotSize = clampRange(prefs.getFloat("slot_size_" + item.id,
                    item.slotSize), 20f, 48f);
        }
    }

    private void saveHudConfig(boolean announce) {
        android.content.SharedPreferences.Editor editor =
                getSharedPreferences("ksmcl_hud", MODE_PRIVATE).edit();
        for (HudItem item : hudItems) {
            editor.putBoolean("enabled_" + item.id, item.enabled);
            editor.putFloat("x_" + item.id, clamp01(item.x));
            editor.putFloat("y_" + item.id, clamp01(item.y));
            editor.putInt("bg_" + item.id, item.backgroundColor);
            editor.putInt("text_" + item.id, item.textColor);
            editor.putInt("border_" + item.id, item.borderColor);
            editor.putFloat("blur_" + item.id,
                    clampRange(item.blur, 0f, 40f));
            editor.putFloat("opacity_" + item.id,
                    clampRange(item.opacity, 0f, 100f));
            editor.putFloat("radius_" + item.id,
                    clampRange(item.cornerRadius, 0f, 60f));
            editor.putInt("sides_" + item.id,
                    item.borderSides & CONTROL_BORDER_ALL);
            editor.putFloat("slot_size_" + item.id,
                    clampRange(item.slotSize, 20f, 48f));
        }
        editor.apply();
        if (announce) {
            showToast("HUD saved");
        }
    }

    private LinearLayout buildHudPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.TOP);

        TextView label = new TextView(this);
        label.setText("HUD Elements");
        label.setTextColor(0xFFB0B7C3);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        panel.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView editButton = menuActionButton("Edit", v -> openHudEditor());
        LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        editParams.topMargin = dp(6);
        panel.addView(editButton, editParams);

        TextView hint = new TextView(this);
        hint.setText("Open Edit and use Import to add HUD elements.");
        hint.setTextColor(0xFFB0B7C3);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hint.setPadding(dp(2), dp(8), dp(2), 0);
        panel.addView(hint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return panel;
    }

    private void importHudItem(HudItem item) {
        if (item == null || item.enabled) {
            return;
        }
        item.enabled = true;
        saveHudConfig(false);
        renderHudOverlay();
        updateHudStats();
        updateHudFpsTracking();
        showToast(item.label + " imported");
    }

    private void renderHudOverlay() {
        if (hudOverlayLayer == null) {
            return;
        }
        hudOverlayLayer.removeAllViews();
        initHudItems();
        for (HudItem item : hudItems) {
            if (!item.enabled) {
                item.view = null;
                continue;
            }
            View view;
            if ("inventory".equals(item.id)) {
                view = new InventoryHudView(this);
                ((InventoryHudView) view).setHudColors(item.textColor,
                        item.borderColor, item.opacity, item.slotSize);
            } else {
                TextView textView = new TextView(this);
                textView.setTextColor(0xFFFFFFFF);
                textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                textView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                textView.setGravity(Gravity.CENTER);
                textView.setSingleLine(true);
                textView.setPadding(dp(8), dp(4), dp(8), dp(4));
                view = textView;
            }
            view.setTag(item);
            item.view = view;
            updateHudViewAppearance(item, view);
            updateHudItemText(item);
            hudOverlayLayer.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            if (hudEditorActive) {
                view.setOnTouchListener(createHudTouchListener(item, view));
            }
            view.post(() -> positionHudView(view, item));
        }
        updateHudStats();
    }

    private static int scaleColorAlpha(int color, float opacity) {
        float factor = Math.max(0f, Math.min(100f, opacity)) / 100f;
        int alpha = Math.round(Color.alpha(color) * factor);
        alpha = Math.max(0, Math.min(255, alpha));
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private void applyControlBlurLayer(View view, float blur) {
        if (view == null) {
            return;
        }
        int desired = blur > 0.01f
                ? View.LAYER_TYPE_SOFTWARE : View.LAYER_TYPE_NONE;
        if (view.getLayerType() != desired) {
            view.setLayerType(desired, null);
        }
    }

    private void updateHudViewAppearance(HudItem item, View view) {
        if (item == null || view == null) {
            return;
        }
        float opacity = clampRange(item.opacity, 0f, 100f);
        float blur = clampRange(item.blur, 0f, 40f);
        if (view instanceof TextView) {
            ((TextView) view).setTextColor(
                    scaleColorAlpha(item.textColor, opacity));
        } else if (view instanceof InventoryHudView) {
            ((InventoryHudView) view).setHudColors(item.textColor,
                    item.borderColor, opacity, item.slotSize);
        }
        view.setBackground(new ControlShapeDrawable(
                scaleColorAlpha(item.backgroundColor, opacity),
                scaleColorAlpha(item.borderColor, opacity),
                dp(Math.round(clampRange(item.cornerRadius, 0f, 60f))),
                dp(2),
                item.borderSides,
                false,
                dp(Math.round(blur))));
        applyControlBlurLayer(view, blur);
        view.setAlpha(1f);
    }

    private void refreshHudItemView(HudItem item) {
        if (item == null || item.view == null) {
            return;
        }
        updateHudViewAppearance(item, item.view);
        updateHudItemText(item);
        positionHudView(item.view, item);
        item.view.post(() -> positionHudView(item.view, item));
    }

    private void positionHudView(View view, HudItem item) {
        if (hudOverlayLayer == null || view == null || item == null) {
            return;
        }
        int layerWidth = hudOverlayLayer.getWidth();
        int layerHeight = hudOverlayLayer.getHeight();
        if (layerWidth <= 0) {
            layerWidth = getResources().getDisplayMetrics().widthPixels;
        }
        if (layerHeight <= 0) {
            layerHeight = getResources().getDisplayMetrics().heightPixels;
        }
        int viewWidth = view.getWidth() > 0 ? view.getWidth() : view.getMeasuredWidth();
        int viewHeight = view.getHeight() > 0 ? view.getHeight() : view.getMeasuredHeight();
        float maxX = Math.max(0f, layerWidth - viewWidth);
        float maxY = Math.max(0f, layerHeight - viewHeight);
        view.setX(clamp01(item.x) * maxX);
        view.setY(clamp01(item.y) * maxY);
    }

    private void positionAllHudViews() {
        if (hudOverlayLayer == null) {
            return;
        }
        for (int i = 0; i < hudOverlayLayer.getChildCount(); i++) {
            View child = hudOverlayLayer.getChildAt(i);
            if (child != null && child.getTag() instanceof HudItem) {
                positionHudView(child, (HudItem) child.getTag());
            }
        }
    }

    private View.OnTouchListener createHudTouchListener(HudItem item, View view) {
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        return new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private float startX;
            private float startY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!hudEditorActive) {
                    return false;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = v.getX();
                        startY = v.getY();
                        moved = false;
                        v.setPressed(true);
                        v.setAlpha(0.8f);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!moved && Math.hypot(dx, dy) > touchSlop) {
                            moved = true;
                        }
                        if (moved) {
                            int layerWidth = hudOverlayLayer != null
                                    ? hudOverlayLayer.getWidth()
                                    : getResources().getDisplayMetrics().widthPixels;
                            int layerHeight = hudOverlayLayer != null
                                    ? hudOverlayLayer.getHeight()
                                    : getResources().getDisplayMetrics().heightPixels;
                            float maxX = Math.max(0f,
                                    layerWidth - v.getWidth());
                            float maxY = Math.max(0f,
                                    layerHeight - v.getHeight());
                            float nx = Math.max(0f, Math.min(maxX, startX + dx));
                            float ny = Math.max(0f, Math.min(maxY, startY + dy));
                            v.setX(nx);
                            v.setY(ny);
                            item.x = maxX > 0f ? nx / maxX : 0f;
                            item.y = maxY > 0f ? ny / maxY : 0f;
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        v.setPressed(false);
                        updateHudViewAppearance(item, v);
                        if (moved) {
                            saveHudConfig(false);
                        } else if (hudEditorActive) {
                            openHudItemConfigPage(item);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        v.setPressed(false);
                        updateHudViewAppearance(item, v);
                        return true;
                    default:
                        return true;
                }
            }
        };
    }

    private void openHudEditor() {
        if (hudEditorActive || controlEditorActive || modeMenuOverlay == null) {
            return;
        }
        initHudItems();
        closeHudImportMenu();
        closeHudConfigPage();
        setControlDropdownOpen(false);
        closeActiveModeDialog();
        releaseSyntheticTouchMouse();
        releaseAllControlKeys();
        hudEditorActive = true;
        resetToolbarPosition(hudEditorTopBar);
        setModeMenuOpen(false);
        if (modeMenuButton != null) {
            modeMenuButton.setVisibility(View.GONE);
        }
        if (controlOverlayLayer != null) {
            controlOverlayLayer.setVisibility(View.GONE);
        }
        renderHudOverlay();
        if (hudEditorTopBar != null) {
            hudEditorTopBar.animate().cancel();
            hudEditorTopBar.setVisibility(View.VISIBLE);
            hudEditorTopBar.setAlpha(0f);
            hudEditorTopBar.animate().alpha(1f).setDuration(160).start();
        }
        updateHudFpsTracking();
    }

    private void closeHudEditor(boolean announce) {
        if (!hudEditorActive) {
            return;
        }
        closeHudImportMenu();
        closeHudConfigPage();
        saveHudConfig(announce);
        hudEditorActive = false;
        if (hudEditorTopBar != null) {
            hudEditorTopBar.animate().cancel();
            hudEditorTopBar.setVisibility(View.GONE);
        }
        if (modeMenuButton != null) {
            modeMenuButton.setVisibility(View.VISIBLE);
        }
        if (controlOverlayLayer != null) {
            controlOverlayLayer.setVisibility(View.VISIBLE);
        }
        renderHudOverlay();
        refreshControlVisibility(true);
        updateHudFpsTracking();
    }

    private View buildHudEditorTopBar() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        SidebarBackdropDrawable barBackground =
                modeSurfaceDrawable(dp(12), 0x40FFFFFF, dp(1));
        scroll.setBackground(barBackground);
        bindModeBackdrop(scroll, barBackground, false);
        scroll.setPadding(dp(6), dp(6), dp(6), dp(6));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        String[] labels = {"Import", "Save", "Exit"};
        View.OnClickListener[] actions = {
                v -> showHudImportMenu(),
                v -> {
                    saveHudConfig(true);
                    closeHudEditor(false);
                },
                v -> closeHudEditor(false)
        };
        for (int i = 0; i < labels.length; i++) {
            TextView button = menuActionButton(labels[i], actions[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
            if (i > 0) {
                params.leftMargin = dp(6);
            }
            row.addView(button, params);
        }
        scroll.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private void closeHudImportMenu() {
        View menu = activeHudImportMenu;
        activeHudImportMenu = null;
        if (menu != null && menu.getParent() instanceof ViewGroup) {
            ((ViewGroup) menu.getParent()).removeView(menu);
        }
    }

    private void dismissHudImportMenu(View menu) {
        if (menu == null) {
            return;
        }
        if (activeHudImportMenu == menu) {
            activeHudImportMenu = null;
        }
        hideSoftKeyboard();
        if (menu.getParent() instanceof ViewGroup) {
            ((ViewGroup) menu.getParent()).removeView(menu);
        }
    }

    private void showHudImportMenu() {
        if (!hudEditorActive || modeMenuOverlay == null) {
            return;
        }
        if (activeHudImportMenu != null) {
            dismissHudImportMenu(activeHudImportMenu);
            return;
        }
        initHudItems();

        final FrameLayout modal = new FrameLayout(this);
        modal.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        modal.setClickable(true);
        modal.setFocusable(true);

        View scrim = new View(this);
        scrim.setBackgroundColor(0x1A000000);
        scrim.setOnClickListener(v -> dismissHudImportMenu(modal));
        modal.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setPadding(dp(6), dp(6), dp(6), dp(6));
        SidebarBackdropDrawable cardBackground = modeCardDrawable(dp(12));
        card.setBackground(cardBackground);
        bindModeBackdrop(card, cardBackground, false);

        EditText search = new EditText(this);
        search.setHint("Search HUD...");
        search.setSingleLine(true);
        search.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        search.setTextColor(0xFFF2F4F7);
        search.setHintTextColor(0xFF8B93A1);
        search.setBackground(roundedBackground(
                0xCC0D1117, dp(8), 0x40FFFFFF, dp(1)));
        search.setPadding(dp(10), dp(8), dp(10), dp(8));
        card.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

        LinearLayout itemList = new LinearLayout(this);
        itemList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        listParams.topMargin = dp(4);
        card.addView(itemList, listParams);

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            itemList.removeAllViews();
            String query = search.getText().toString().trim()
                    .toLowerCase(Locale.US);
            int shown = 0;
            for (final HudItem item : hudItems) {
                String label = item.label == null ? item.id : item.label;
                String id = item.id == null ? "" : item.id;
                if (!query.isEmpty()
                        && !label.toLowerCase(Locale.US).contains(query)
                        && !id.toLowerCase(Locale.US).contains(query)) {
                    continue;
                }
                shown++;
                boolean imported = item.enabled;
                TextView row = new TextView(this);
                row.setText(imported ? label + "  \u2713" : label);
                row.setTextColor(imported ? 0xFF8B93A1 : 0xFFD0D5DD);
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                row.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setSingleLine(true);
                row.setPadding(dp(12), 0, dp(12), 0);
                row.setAlpha(imported ? 0.65f : 1f);
                row.setBackground(pressableBackground(0x00000000, dp(8), 0, 0));
                row.setClickable(true);
                row.setFocusable(true);
                row.setContentDescription(
                        imported ? label + " imported" : "Import " + label);
                if (imported) {
                    row.setOnClickListener(v -> showToast(label + " already imported"));
                } else {
                    row.setOnClickListener(v -> {
                        importHudItem(item);
                        rebuild[0].run();
                    });
                }
                itemList.addView(row, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            }
            if (shown == 0) {
                TextView empty = new TextView(this);
                empty.setText("No HUD items found");
                empty.setTextColor(0xFF8B93A1);
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                empty.setGravity(Gravity.CENTER_VERTICAL);
                empty.setPadding(dp(12), 0, dp(12), 0);
                itemList.addView(empty, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count,
                    int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before,
                    int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                rebuild[0].run();
            }
        });
        rebuild[0].run();

        int cardWidth = dp(240);
        int rootWidth = modeMenuOverlay.getWidth() > 0
                ? modeMenuOverlay.getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        int rootHeight = modeMenuOverlay.getHeight() > 0
                ? modeMenuOverlay.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        int estimatedHeight = dp(56) + Math.min(4, Math.max(1, hudItems.size()))
                * dp(42) + dp(20);
        int left = dp(12);
        int top = dp(66);
        if (hudEditorTopBar != null) {
            left = Math.round(hudEditorTopBar.getX());
            top = Math.round(hudEditorTopBar.getY()
                    + hudEditorTopBar.getHeight() + dp(8));
            if (top + estimatedHeight > rootHeight - dp(8)) {
                top = Math.max(dp(8), Math.round(hudEditorTopBar.getY())
                        - estimatedHeight - dp(8));
            }
        }
        left = Math.max(dp(8), Math.min(rootWidth - cardWidth - dp(8), left));
        top = Math.max(dp(8), Math.min(rootHeight - dp(80), top));
        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        cardParams.leftMargin = left;
        cardParams.topMargin = top;
        modal.addView(card, cardParams);
        activeHudImportMenu = modal;
        modeMenuOverlay.addView(modal, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        modal.bringToFront();
        modal.setAlpha(0f);
        modal.animate().alpha(1f).setDuration(160).start();
    }

    private void removeConfigPageFromOverlay(View page) {
        if (page == null) {
            return;
        }
        View target = page;
        if (page.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) page.getParent();
            if (parent != modeMenuOverlay) {
                target = parent;
            }
        }
        if (target.getParent() instanceof ViewGroup) {
            ((ViewGroup) target.getParent()).removeView(target);
        }
    }

    private void bringConfigPageToFront(View page) {
        if (page == null) {
            return;
        }
        if (page.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) page.getParent();
            if (parent != modeMenuOverlay) {
                parent.bringToFront();
                return;
            }
        }
        page.bringToFront();
    }

    private void closeHudConfigPage() {
        removeConfigPageFromOverlay(hudConfigPage);
        hudConfigPage = null;
        hideSoftKeyboard();
    }

    private void openHudItemConfigPage(HudItem item) {
        if (!hudEditorActive || item == null || modeMenuOverlay == null) {
            return;
        }
        closeHudImportMenu();
        closeHudConfigPage();

        FrameLayout page = new FrameLayout(this);
        SidebarBackdropDrawable pageBackground = modeCardDrawable(dp(18));
        page.setBackground(pageBackground);
        bindModeBackdrop(page, pageBackground, false);
        page.setClickable(true);
        page.setFocusable(true);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16), dp(14), dp(16), dp(12));
        page.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        String itemLabel = item.label == null || item.label.trim().isEmpty()
                ? "HUD" : item.label;
        title.setText(itemLabel + " Config");
        title.setTextColor(0xFFF2F4F7);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setSingleLine(true);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView doneButton = menuActionButton("Done", v -> {
            saveHudConfig(false);
            closeHudConfigPage();
        });
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        doneParams.leftMargin = dp(8);
        header.addView(doneButton, doneParams);
        column.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(18));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(configSectionLabel("Colours"),
                configSectionLabelParams(dp(16)));
        final TextView[] colorButtons = new TextView[3];
        LinearLayout colorRow = new LinearLayout(this);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        colorButtons[0] = menuActionButton(
                colorButtonLabel("Background", item.backgroundColor),
                v -> showControlColorDialog("Background Colour",
                        item.backgroundColor, color -> {
                            item.backgroundColor = color;
                            colorButtons[0].setText(
                                    colorButtonLabel("Background", color));
                            refreshHudItemView(item);
                        }));
        colorButtons[1] = menuActionButton(
                colorButtonLabel("Text", item.textColor),
                v -> showControlColorDialog("Text Colour", item.textColor,
                        color -> {
                            item.textColor = color;
                            colorButtons[1].setText(
                                    colorButtonLabel("Text", color));
                            refreshHudItemView(item);
                        }));
        colorButtons[2] = menuActionButton(
                colorButtonLabel("Border", item.borderColor),
                v -> showControlColorDialog("Border Colour", item.borderColor,
                        color -> {
                            item.borderColor = color;
                            colorButtons[2].setText(
                                    colorButtonLabel("Border", color));
                            refreshHudItemView(item);
                        }));
        for (int i = 0; i < colorButtons.length; i++) {
            TextView colorButton = colorButtons[i];
            colorButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            colorButton.setPadding(dp(4), 0, dp(4), 0);
            LinearLayout.LayoutParams colorParams = new LinearLayout.LayoutParams(
                    0, dp(42), 1f);
            if (i > 0) {
                colorParams.leftMargin = dp(6);
            }
            colorRow.addView(colorButton, colorParams);
        }
        content.addView(colorRow, configButtonParams(dp(8)));

        ConfigSliderRow radiusRow = buildConfigSliderRow(
                "Border radius", 0, 60, Math.round(item.cornerRadius), " dp",
                value -> {
                    item.cornerRadius = value;
                    refreshHudItemView(item);
                });
        content.addView(radiusRow.view, configSliderParams());

        content.addView(configSectionLabel("Effects"),
                configSectionLabelParams(dp(16)));
        ConfigSliderRow blurRow = buildConfigSliderRow(
                "Blur", 0, 40, Math.round(clampRange(item.blur, 0f, 40f)), " px",
                value -> {
                    item.blur = value;
                    refreshHudItemView(item);
                });
        ConfigSliderRow opacityRow = buildConfigSliderRow(
                "Opacity", 0, 100,
                Math.round(clampRange(item.opacity, 0f, 100f)), "%",
                value -> {
                    item.opacity = value;
                    refreshHudItemView(item);
                });
        content.addView(configSliderPair(blurRow, opacityRow),
                configSliderParams());

        content.addView(configSectionLabel("Border sides"),
                configSectionLabelParams(dp(16)));
        HorizontalScrollView borderScroll = new HorizontalScrollView(this);
        borderScroll.setHorizontalScrollBarEnabled(false);
        borderScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout borderRow = new LinearLayout(this);
        borderRow.setOrientation(LinearLayout.HORIZONTAL);
        borderRow.setGravity(Gravity.CENTER_VERTICAL);
        String[] borderLabels = {"All", "Top", "Right", "Bottom", "Left"};
        final int[] borderValues = {
                CONTROL_BORDER_ALL, CONTROL_BORDER_TOP, CONTROL_BORDER_RIGHT,
                CONTROL_BORDER_BOTTOM, CONTROL_BORDER_LEFT
        };
        final ArrayList<TextView> borderChips = new ArrayList<>();
        final Runnable[] updateChips = new Runnable[1];
        updateChips[0] = () -> {
            int sides = item.borderSides & CONTROL_BORDER_ALL;
            for (int i = 0; i < borderChips.size(); i++) {
                boolean selected = i == 0
                        ? sides == CONTROL_BORDER_ALL
                        : (sides & borderValues[i]) != 0;
                styleConfigChip(borderChips.get(i), selected);
            }
        };
        for (int i = 0; i < borderLabels.length; i++) {
            final int index = i;
            TextView chip = createConfigChip(borderLabels[i]);
            chip.setOnClickListener(v -> {
                if (index == 0) {
                    item.borderSides = (item.borderSides & CONTROL_BORDER_ALL)
                            == CONTROL_BORDER_ALL ? 0 : CONTROL_BORDER_ALL;
                } else {
                    item.borderSides = (item.borderSides & CONTROL_BORDER_ALL)
                            ^ borderValues[index];
                }
                updateChips[0].run();
                refreshHudItemView(item);
            });
            borderChips.add(chip);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            if (i > 0) {
                chipParams.leftMargin = dp(6);
            }
            borderRow.addView(chip, chipParams);
        }
        updateChips[0].run();
        borderScroll.addView(borderRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams borderScrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        borderScrollParams.topMargin = dp(6);
        content.addView(borderScroll, borderScrollParams);

        if ("inventory".equals(item.id)) {
            content.addView(configSectionLabel("Inventory"),
                    configSectionLabelParams(dp(16)));
            ConfigSliderRow slotSizeRow = buildConfigSliderRow(
                    "Slot size", 20, 48, Math.round(item.slotSize), " dp",
                    value -> {
                        item.slotSize = value;
                        refreshHudItemView(item);
                    });
            content.addView(slotSizeRow.view, configSliderParams());
        }

        content.addView(configSectionLabel("Position"),
                configSectionLabelParams(dp(16)));
        ConfigSliderRow xRow = buildConfigSliderRow(
                "X", 0, 100, Math.round(clamp01(item.x) * 100f), "%",
                value -> {
                    item.x = value / 100f;
                    refreshHudItemView(item);
                });
        ConfigSliderRow yRow = buildConfigSliderRow(
                "Y", 0, 100, Math.round(clamp01(item.y) * 100f), "%",
                value -> {
                    item.y = value / 100f;
                    refreshHudItemView(item);
                });
        content.addView(configSliderPair(xRow, yRow), configSliderParams());

        content.addView(configSectionLabel("Manage"),
                configSectionLabelParams(dp(16)));
        TextView removeButton = dangerActionButton("Remove HUD Element",
                v -> removeHudItem(item));
        content.addView(removeButton, configButtonParams(dp(6)));

        hudConfigPage = page;
        addCenteredConfigPage(page, column, scroll, () -> {
            saveHudConfig(false);
            closeHudConfigPage();
        });
        if (hudEditorTopBar != null) {
            hudEditorTopBar.bringToFront();
        }
    }

    private void removeHudItem(HudItem item) {
        if (item == null) {
            return;
        }
        item.enabled = false;
        saveHudConfig(false);
        closeHudConfigPage();
        renderHudOverlay();
        updateHudStats();
        updateHudFpsTracking();
        String label = item.label == null || item.label.trim().isEmpty()
                ? "HUD element" : item.label;
        showToast(label + " removed");
    }

    private String readHudInventoryData() {
        try {
            String data = nativeReadInventory();
            return data == null ? "" : data;
        } catch (Throwable error) {
            Log.w(TAG, "Unable to read inventory HUD data", error);
            return "";
        }
    }

    private void updateHudItemText(HudItem item) {
        if (item == null || item.view == null) {
            return;
        }
        if ("inventory".equals(item.id)) {
            if (item.view instanceof InventoryHudView) {
                ((InventoryHudView) item.view)
                        .setInventoryData(readHudInventoryData());
            }
            return;
        }
        StringBuilder text = new StringBuilder();
        if ("fps".equals(item.id)) {
            text.append("FPS: ").append(
                    hudLastFps >= 0 ? String.valueOf(hudLastFps) : "--");
        } else if ("cpu".equals(item.id)) {
            text.append("CPU: ").append(
                    hudLastCpuPercent >= 0 ? hudLastCpuPercent + "%" : "--");
        } else if ("gpu".equals(item.id)) {
            text.append("GPU: ").append(
                    hudLastGpuPercent >= 0 ? hudLastGpuPercent + "%" : "N/A");
        } else if ("ram".equals(item.id)) {
            text.append("RAM: ").append(
                    hudLastRamText == null ? "--" : hudLastRamText);
        } else {
            text.append(item.label);
        }
        if (item.view instanceof TextView) {
            ((TextView) item.view).setText(text.toString());
        }
    }

    private void updateHudStats() {
        sampleHudFps();
        sampleHudCpu();
        hudLastGpuPercent = readHudGpuPercent();
        hudLastRamText = readHudRamText();
        for (HudItem item : hudItems) {
            updateHudItemText(item);
        }
    }

    private boolean isHudFpsNeeded() {
        if (hudOverlayLayer == null || !runtimeStarted || failed) {
            return false;
        }
        if (hudEditorActive) {
            return true;
        }
        for (HudItem item : hudItems) {
            if ("fps".equals(item.id) && item.enabled) {
                return true;
            }
        }
        return false;
    }

    private void ensureHudFpsHook() {
        if (hudFpsHookInstalled) {
            return;
        }
        int slots = nativeInstallFpsHook();
        if (slots > 0) {
            hudFpsHookInstalled = true;
            Log.i(TAG, "FPS frame hook installed on " + slots + " GOT slot(s)");
        }
    }

    private void sampleHudFps() {
        if (!isHudFpsNeeded()) {
            hudLastFps = -1;
            return;
        }
        ensureHudFpsHook();
        if (!hudFpsHookInstalled) {
            hudLastFps = -1;
            return;
        }
        long frames = nativeGetFrameCount();
        long now = System.nanoTime();
        if (hudFpsLastFrameCount < 0L || hudFpsLastSampleNanos <= 0L) {
            hudFpsLastFrameCount = frames;
            hudFpsLastSampleNanos = now;
            return;
        }
        long elapsed = now - hudFpsLastSampleNanos;
        if (elapsed < 200_000_000L) {
            return;
        }
        long deltaFrames = frames - hudFpsLastFrameCount;
        if (deltaFrames < 0L) {
            deltaFrames = frames;
        }
        double fps = deltaFrames * 1_000_000_000.0 / elapsed;
        hudLastFps = (int) Math.max(0L, Math.min(999L, Math.round(fps)));
        hudFpsLastFrameCount = frames;
        hudFpsLastSampleNanos = now;
    }

    private void sampleHudCpu() {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/proc/stat"));
            String line = reader.readLine();
            if (line == null || !line.startsWith("cpu")) {
                return;
            }
            String[] parts = line.trim().split("\\s+");
            long total = 0L;
            long idle = 0L;
            for (int i = 1; i < parts.length; i++) {
                try {
                    long value = Long.parseLong(parts[i]);
                    total += value;
                    if (i == 4 || i == 5) {
                        idle += value;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            if (total <= 0L) {
                return;
            }
            if (hudLastCpuTotalTicks >= 0L && total > hudLastCpuTotalTicks) {
                long totalDelta = total - hudLastCpuTotalTicks;
                long idleDelta = idle - hudLastCpuIdleTicks;
                float percent = (totalDelta - idleDelta) * 100f / totalDelta;
                hudLastCpuPercent = Math.max(0, Math.min(100,
                        Math.round(percent)));
            } else {
                float percent = (total - idle) * 100f / total;
                hudLastCpuPercent = Math.max(0, Math.min(100,
                        Math.round(percent)));
            }
            hudLastCpuTotalTicks = total;
            hudLastCpuIdleTicks = idle;
        } catch (Throwable ignored) {
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    private int readHudGpuPercent() {
        String[] paths = {
                "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
                "/sys/devices/platform/kgsl-3d0.0/kgsl/kgsl-3d0/gpu_busy_percentage",
                "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
                "/sys/kernel/gpu/gpu_busy",
                "/sys/devices/platform/gpu/busy"
        };
        for (String path : paths) {
            File file = new File(path);
            if (!file.isFile() || !file.canRead()) {
                continue;
            }
            BufferedReader reader = null;
            try {
                reader = new BufferedReader(new FileReader(file));
                String line = reader.readLine();
                if (line == null) {
                    continue;
                }
                String value = line.trim().replace("%", "").trim();
                int space = value.indexOf(' ');
                if (space > 0) {
                    value = value.substring(0, space);
                }
                float percent = Float.parseFloat(value);
                return Math.max(0, Math.min(100, Math.round(percent)));
            } catch (Throwable ignored) {
            } finally {
                if (reader != null) {
                    try {
                        reader.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }
        return -1;
    }

    private String readHudRamText() {
        try {
            ActivityManager manager =
                    (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (manager == null) {
                return "--";
            }
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            manager.getMemoryInfo(info);
            if (info.totalMem <= 0L) {
                return "--";
            }
            double totalGb = info.totalMem / 1073741824.0;
            double usedGb = (info.totalMem - info.availMem) / 1073741824.0;
            return String.format(Locale.US, "%.1f/%.1f GB", usedGb, totalGb);
        } catch (Throwable ignored) {
            return "--";
        }
    }

    private void updateHudFpsTracking() {
        boolean need = isHudFpsNeeded();
        if (need && !hudFpsTracking) {
            hudFpsTracking = true;
            hudFpsLastFrameCount = -1L;
            hudFpsLastSampleNanos = 0L;
            hudLastFps = -1;
            ensureHudFpsHook();
        } else if (!need && hudFpsTracking) {
            hudFpsTracking = false;
            hudFpsLastFrameCount = -1L;
            hudFpsLastSampleNanos = 0L;
            hudLastFps = -1;
            for (HudItem item : hudItems) {
                if ("fps".equals(item.id)) {
                    updateHudItemText(item);
                }
            }
        }
    }

    private void showControlPresetMenu() {
        setControlDropdownOpen(!controlDropdownOpen);
    }

    private void rebuildControlDropdown() {
        if (controlDropdownList == null) {
            return;
        }
        controlDropdownList.removeAllViews();
        boolean canDelete = controlPresets.size() > 1;
        for (int i = 0; i < controlPresets.size(); i++) {
            final ControlPreset preset = controlPresets.get(i);
            boolean selected = preset == activeControlPreset;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView item = new TextView(this);
            item.setText(preset.name);
            item.setTextColor(selected ? 0xFFFFFFFF : 0xFFD0D5DD);
            item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            item.setTypeface(Typeface.DEFAULT,
                    selected ? Typeface.BOLD : Typeface.NORMAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setSingleLine(true);
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setPadding(dp(12), 0, dp(8), 0);
            item.setBackground(pressableBackground(
                    selected ? ((overlayAccent & 0x00FFFFFF) | 0x33000000) : 0x00000000,
                    dp(8), 0, 0));
            item.setClickable(true);
            item.setFocusable(true);
            item.setOnClickListener(v -> {
                selectControlPreset(preset);
                setControlDropdownOpen(false);
            });
            row.addView(item, new LinearLayout.LayoutParams(
                    0, dp(40), 1f));

            ImageView downloadButton = menuSvgIconButton("download",
                    "Download " + preset.name + " control", 32, true,
                    v -> {
                        setControlDropdownOpen(false);
                        downloadControlPreset(preset);
                    });
            LinearLayout.LayoutParams downloadParams = new LinearLayout.LayoutParams(
                    dp(32), dp(32));
            downloadParams.leftMargin = dp(2);
            downloadParams.rightMargin = dp(2);
            row.addView(downloadButton, downloadParams);

            ImageView deleteButton = menuSvgIconButton("delete",
                    "Delete " + preset.name + " control", 32, canDelete,
                    v -> deleteControlPreset(preset));
            LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(
                    dp(32), dp(32));
            deleteParams.rightMargin = dp(2);
            row.addView(deleteButton, deleteParams);

            controlDropdownList.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        }
    }

    private void setControlDropdownOpen(boolean open) {
        if (controlDropdownContainer == null || controlDropdownOpen == open) {
            return;
        }
        controlDropdownOpen = open;
        if (controlDropdownAnimator != null) {
            controlDropdownAnimator.cancel();
            controlDropdownAnimator = null;
        }
        controlDropdownContainer.animate().cancel();
        if (open) {
            rebuildControlDropdown();
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams)
                    controlDropdownContainer.getLayoutParams();
            params.height = 0;
            controlDropdownContainer.setLayoutParams(params);
            controlDropdownContainer.setVisibility(View.VISIBLE);
            controlDropdownContainer.setAlpha(0f);
            controlDropdownContainer.setTranslationY(-dp(6));
            controlDropdownContainer.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(180)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
            int targetHeight = Math.min(
                    Math.max(1, controlPresets.size()) * dp(40) + dp(8), dp(216));
            ValueAnimator animator = ValueAnimator.ofInt(0, targetHeight);
            animator.setDuration(200);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(animation -> {
                if (!controlDropdownOpen) {
                    return;
                }
                int height = (Integer) animation.getAnimatedValue();
                ViewGroup.LayoutParams layoutParams = controlDropdownContainer.getLayoutParams();
                if (layoutParams.height != height) {
                    layoutParams.height = height;
                    controlDropdownContainer.setLayoutParams(layoutParams);
                }
            });
            animator.start();
            controlDropdownAnimator = animator;
        } else {
            controlDropdownContainer.animate()
                    .alpha(0f)
                    .translationY(-dp(4))
                    .setDuration(140)
                    .setInterpolator(new AccelerateInterpolator())
                    .start();
            ValueAnimator animator = ValueAnimator.ofInt(
                    Math.max(0, controlDropdownContainer.getHeight()), 0);
            animator.setDuration(160);
            animator.setInterpolator(new AccelerateInterpolator());
            animator.addUpdateListener(animation -> {
                int height = (Integer) animation.getAnimatedValue();
                ViewGroup.LayoutParams layoutParams = controlDropdownContainer.getLayoutParams();
                if (layoutParams.height != height) {
                    layoutParams.height = height;
                    controlDropdownContainer.setLayoutParams(layoutParams);
                }
            });
            animator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(android.animation.Animator animation) {
                    if (!controlDropdownOpen && controlDropdownContainer != null) {
                        controlDropdownContainer.setVisibility(View.GONE);
                        controlDropdownContainer.setTranslationY(0f);
                        controlDropdownContainer.setAlpha(1f);
                        ViewGroup.LayoutParams layoutParams =
                                controlDropdownContainer.getLayoutParams();
                        layoutParams.height = 0;
                        controlDropdownContainer.setLayoutParams(layoutParams);
                    }
                }
            });
            animator.start();
            controlDropdownAnimator = animator;
        }
    }

    private void closeActiveModeDialog() {
        View dialog = activeModeDialog;
        activeModeDialog = null;
        if (dialog != null && dialog.getParent() instanceof ViewGroup) {
            ((ViewGroup) dialog.getParent()).removeView(dialog);
        }
        hideSoftKeyboard();
    }

    private void dismissModeDialog(View modal) {
        if (modal == null) {
            return;
        }
        if (activeModeDialog == modal) {
            activeModeDialog = null;
        }
        hideSoftKeyboard();
        if (!(modal.getParent() instanceof ViewGroup)) {
            return;
        }
        modal.animate().cancel();
        Object tag = modal.getTag();
        if (tag instanceof View) {
            ((View) tag).animate().cancel();
            ((View) tag).animate()
                    .alpha(0f)
                    .translationY(dp(6))
                    .setDuration(140)
                    .setInterpolator(new AccelerateInterpolator())
                    .start();
        }
        modal.animate()
                .alpha(0f)
                .setDuration(140)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (modal.getParent() instanceof ViewGroup) {
                        ((ViewGroup) modal.getParent()).removeView(modal);
                    }
                })
                .start();
    }

    private View showModeDialog(String title, View content, String positiveLabel,
            ModeDialogPositive positiveAction) {
        if (modeMenuOverlay == null) {
            return null;
        }
        closeActiveModeDialog();
        FrameLayout modal = new FrameLayout(this);
        modal.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        modal.setClickable(true);
        modal.setFocusable(true);

        View scrim = new View(this);
        scrim.setBackgroundColor(0x66000000);
        scrim.setOnClickListener(v -> dismissModeDialog(modal));
        modal.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setPadding(dp(18), dp(14), dp(18), dp(12));
        SidebarBackdropDrawable cardBackground = modeCardDrawable(dp(18));
        card.setBackground(cardBackground);
        bindModeBackdrop(card, cardBackground, false);

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int cardWidth = Math.max(dp(240), Math.min(dp(460), screenWidth - dp(32)));
        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        modal.addView(card, cardParams);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(0xFFF2F4F7);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        titleView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        titleView.setSingleLine(true);
        card.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams contentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        contentParams.topMargin = dp(10);
        card.addView(content, contentParams);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        TextView cancel = menuActionButton("Cancel", v -> dismissModeDialog(modal));
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, dp(42), 1f));
        TextView positive = menuActionButton(positiveLabel, v -> {
            if (positiveAction != null) {
                positiveAction.onClick(() -> dismissModeDialog(modal));
            }
        });
        LinearLayout.LayoutParams positiveParams = new LinearLayout.LayoutParams(
                0, dp(42), 1f);
        positiveParams.leftMargin = dp(10);
        buttons.addView(positive, positiveParams);
        LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsParams.topMargin = dp(12);
        card.addView(buttons, buttonsParams);

        modal.setTag(card);
        activeModeDialog = modal;
        modal.setAlpha(0f);
        card.setAlpha(0f);
        card.setTranslationY(dp(10));
        modeMenuOverlay.addView(modal, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        modal.bringToFront();
        modal.animate()
                .alpha(1f)
                .setDuration(160)
                .setInterpolator(new DecelerateInterpolator())
                .start();
        card.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(200)
                .setInterpolator(new DecelerateInterpolator())
                .start();
        return modal;
    }

    private void promptControlName(String title, String initial, String positive,
            ControlNameCallback callback) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        styleConfigInput(input);
        input.setHint("Control name");
        if (initial != null) {
            input.setText(initial);
            input.setSelection(input.getText().length());
        }
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        showModeDialog(title, container, positive, dismiss -> {
            String name = input.getText() == null
                    ? "" : input.getText().toString().trim();
            if (name.isEmpty()) {
                showToast("Enter a control name");
                return;
            }
            dismiss.run();
            callback.onName(name);
        });
        input.requestFocus();
    }

    private void promptNewControlPreset() {
        promptControlName("New Control", "", "Create", name -> {
            ControlPreset existing = findControlPreset(name);
            if (existing != null) {
                selectControlPreset(existing);
                showToast("Control already exists");
                return;
            }
            ControlPreset preset = new ControlPreset();
            preset.name = name;
            controlPresets.add(preset);
            selectControlPreset(preset);
            showToast("Created control: " + name);
        });
    }

    private void selectControlPreset(ControlPreset preset) {
        if (preset == null) {
            return;
        }
        setControlDropdownOpen(false);
        activeControlPreset = preset;
        updateControlDropdownLabel();
        renderControlOverlay();
        saveControlPresets(false);
    }

    private ControlPreset cloneControlPreset(ControlPreset source, String newName) {
        ControlPreset copy = new ControlPreset();
        copy.name = newName;
        if (source == null) {
            return copy;
        }
        for (ControlItem item : source.items) {
            ControlItem cloned = copyControlItem(item);
            if (cloned != null) {
                copy.items.add(cloned);
            }
        }
        return copy;
    }

    private void openControlEditor() {
        if (controlEditorActive) {
            return;
        }
        if (activeControlPreset == null) {
            loadControlPresets();
        }
        setControlDropdownOpen(false);
        releaseSyntheticTouchMouse();
        controlEditorActive = true;
        resetToolbarPosition(controlEditorTopBar);
        setModeMenuOpen(false);
        if (modeMenuButton != null) {
            modeMenuButton.setVisibility(View.GONE);
        }
        renderControlOverlay();
        final FrameLayout overlay = modeMenuOverlay;
        if (overlay != null && controlEditorTopBar != null) {
            controlEditorTopBar.setVisibility(View.GONE);
            overlay.postDelayed(() -> {
                if (controlEditorActive && controlEditorTopBar != null) {
                    controlEditorTopBar.setVisibility(View.VISIBLE);
                    controlEditorTopBar.setAlpha(0f);
                    controlEditorTopBar.animate().alpha(1f)
                            .setDuration(160).start();
                }
            }, 240);
        } else if (controlEditorTopBar != null) {
            controlEditorTopBar.setVisibility(View.VISIBLE);
        }
    }

    private void closeControlEditor(boolean reloadFromDisk) {
        closeControlConfigPage();
        closeActiveModeDialog();
        closeAddControlMenu();
        controlEditorActive = false;
        if (controlEditorTopBar != null) {
            controlEditorTopBar.animate().cancel();
            controlEditorTopBar.setVisibility(View.GONE);
        }
        if (modeMenuButton != null) {
            modeMenuButton.setVisibility(View.VISIBLE);
        }
        if (reloadFromDisk) {
            loadControlPresets();
        }
        renderControlOverlay();
    }

    private void makeToolbarMovable(View toolbar) {
        if (toolbar == null) {
            return;
        }
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        View.OnTouchListener listener = new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private float startTransX;
            private float startTransY;
            private boolean moved;
            private View pressedChild;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                View parent = toolbar.getParent() instanceof View
                        ? (View) toolbar.getParent() : null;
                if (parent == null) {
                    return false;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startTransX = toolbar.getTranslationX();
                        startTransY = toolbar.getTranslationY();
                        moved = false;
                        pressedChild = v != toolbar ? v : null;
                        if (pressedChild != null) {
                            pressedChild.setPressed(true);
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!moved && Math.hypot(dx, dy) > touchSlop) {
                            moved = true;
                            if (pressedChild != null) {
                                pressedChild.setPressed(false);
                            }
                        }
                        if (moved) {
                            FrameLayout.LayoutParams params =
                                    (FrameLayout.LayoutParams)
                                            toolbar.getLayoutParams();
                            float baseX = (parent.getWidth()
                                    - toolbar.getWidth()) / 2f;
                            float baseY = params.topMargin;
                            float maxTx = Math.max(0f,
                                    parent.getWidth() - toolbar.getWidth() - baseX);
                            float minTx = -Math.max(0f, baseX);
                            float maxTy = Math.max(0f, parent.getHeight()
                                    - toolbar.getHeight() - baseY);
                            toolbar.setTranslationX(clampRange(startTransX + dx,
                                    minTx, maxTx));
                            toolbar.setTranslationY(clampRange(startTransY + dy,
                                    -baseY, maxTy));
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (pressedChild != null) {
                            pressedChild.setPressed(false);
                        }
                        if (!moved && pressedChild != null
                                && pressedChild.isClickable()) {
                            pressedChild.performClick();
                        }
                        pressedChild = null;
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        if (pressedChild != null) {
                            pressedChild.setPressed(false);
                        }
                        pressedChild = null;
                        return true;
                    default:
                        return true;
                }
            }
        };
        attachToolbarDragListener(toolbar, listener);
    }

    private void attachToolbarDragListener(View view, View.OnTouchListener listener) {
        if (view == null) {
            return;
        }
        view.setOnTouchListener(listener);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                attachToolbarDragListener(group.getChildAt(i), listener);
            }
        }
    }

    private void resetToolbarPosition(View toolbar) {
        if (toolbar == null) {
            return;
        }
        toolbar.setTranslationX(0f);
        toolbar.setTranslationY(0f);
    }

    private View buildControlEditorTopBar() {
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        SidebarBackdropDrawable barBackground =
                modeSurfaceDrawable(dp(12), 0x40FFFFFF, dp(1));
        scroll.setBackground(barBackground);
        bindModeBackdrop(scroll, barBackground, false);
        scroll.setPadding(dp(6), dp(6), dp(6), dp(6));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        String[] labels = {"Add", "Save", "Save As", "Exit"};
        View.OnClickListener[] actions = {
                v -> showAddControlMenu(),
                v -> {
                    if (saveControlPresets(true)) {
                        closeControlEditor(false);
                    }
                },
                v -> promptSaveControlAs(),
                v -> closeControlEditor(true)
        };
        for (int i = 0; i < labels.length; i++) {
            TextView button = menuActionButton(labels[i], actions[i]);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
            if (i > 0) {
                params.leftMargin = dp(6);
            }
            row.addView(button, params);
        }
        scroll.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return scroll;
    }

    private void promptSaveControlAs() {
        if (activeControlPreset == null) {
            return;
        }
        promptControlName("Save Control As", activeControlPreset.name + " Copy",
                "Save", name -> {
                    if (findControlPreset(name) != null) {
                        showToast("Control name already exists");
                        return;
                    }
                    ControlPreset copy = cloneControlPreset(activeControlPreset, name);
                    controlPresets.add(copy);
                    activeControlPreset = copy;
                    updateControlDropdownLabel();
                    if (saveControlPresets(true)) {
                        closeControlEditor(false);
                    }
                });
    }

    private void closeAddControlMenu() {
        View menu = activeAddControlMenu;
        activeAddControlMenu = null;
        if (menu != null && menu.getParent() instanceof ViewGroup) {
            menu.animate().cancel();
            Object tag = menu.getTag();
            if (tag instanceof View) {
                ((View) tag).animate().cancel();
            }
            ((ViewGroup) menu.getParent()).removeView(menu);
        }
    }

    private void dismissAddControlMenu(View menu) {
        if (menu == null) {
            return;
        }
        if (activeAddControlMenu == menu) {
            activeAddControlMenu = null;
        }
        if (!(menu.getParent() instanceof ViewGroup)) {
            return;
        }
        menu.animate().cancel();
        Object tag = menu.getTag();
        if (tag instanceof View) {
            ((View) tag).animate().cancel();
            ((View) tag).animate()
                    .alpha(0f)
                    .setDuration(130)
                    .setInterpolator(new AccelerateInterpolator())
                    .start();
        }
        menu.animate()
                .alpha(0f)
                .setDuration(130)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> {
                    if (menu.getParent() instanceof ViewGroup) {
                        ((ViewGroup) menu.getParent()).removeView(menu);
                    }
                })
                .start();
    }

    private void showAddControlMenu() {
        if (!controlEditorActive || modeMenuOverlay == null) {
            return;
        }
        if (activeAddControlMenu != null) {
            dismissAddControlMenu(activeAddControlMenu);
            return;
        }
        FrameLayout modal = new FrameLayout(this);
        modal.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        modal.setClickable(true);
        modal.setFocusable(true);

        View scrim = new View(this);
        scrim.setBackgroundColor(0x1A000000);
        scrim.setOnClickListener(v -> dismissAddControlMenu(modal));
        modal.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setPadding(dp(4), dp(4), dp(4), dp(4));
        SidebarBackdropDrawable cardBackground = modeCardDrawable(dp(10));
        card.setBackground(cardBackground);
        bindModeBackdrop(card, cardBackground, false);

        String[] labels = {"Button", "Joystick"};
        String[] types = {"button", "joystick"};
        for (int i = 0; i < labels.length; i++) {
            final String type = types[i];
            TextView item = new TextView(this);
            item.setText(labels[i]);
            item.setTextColor(0xFFD0D5DD);
            item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            item.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setSingleLine(true);
            item.setPadding(dp(12), 0, dp(12), 0);
            item.setBackground(pressableBackground(0x00000000, dp(8), 0, 0));
            item.setClickable(true);
            item.setFocusable(true);
            item.setOnClickListener(v -> {
                dismissAddControlMenu(modal);
                addControlItem(type);
            });
            card.addView(item, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        }

        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                dp(210), 0, Gravity.TOP | Gravity.START);
        cardParams.leftMargin = dp(12);
        cardParams.topMargin = dp(66);
        card.setAlpha(0f);
        modal.addView(card, cardParams);
        modal.setTag(card);
        activeAddControlMenu = modal;
        modeMenuOverlay.addView(modal, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        modal.bringToFront();
        modal.animate()
                .alpha(1f)
                .setDuration(160)
                .setInterpolator(new DecelerateInterpolator())
                .start();
        int targetHeight = labels.length * dp(42) + dp(8);
        card.animate()
                .alpha(1f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .start();
        ValueAnimator animator = ValueAnimator.ofInt(0, targetHeight);
        animator.setDuration(200);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(animation -> {
            int height = (Integer) animation.getAnimatedValue();
            ViewGroup.LayoutParams params = card.getLayoutParams();
            if (params.height != height) {
                params.height = height;
                card.setLayoutParams(params);
            }
        });
        animator.start();
    }

    private void addControlItem(String type) {
        if (activeControlPreset == null) {
            loadControlPresets();
        }
        ControlItem item = new ControlItem();
        item.id = "ctrl-" + System.currentTimeMillis() + "-" + (++controlIdCounter);
        item.type = type;
        item.label = type.equals("joystick") ? "Joystick" : "Button";
        item.keyName = "Unassigned";
        item.keyCode = 0;
        item.actionModes = CONTROL_ACTION_SINGLE;
        item.clickDurationMs = 100;
        if (type.equals("joystick")) {
            item.width = 92f;
            item.height = 92f;
            item.cornerRadius = 60f;
            item.ballWidth = 40f;
            item.ballHeight = 40f;
            item.ballRadius = 20f;
        }
        int count = activeControlPreset.items.size();
        item.x = Math.min(0.82f, 0.32f + (count % 4) * 0.09f);
        item.y = Math.min(0.78f, 0.32f + (count % 4) * 0.09f);
        activeControlPreset.items.add(item);
        renderControlOverlay();
        showToast("Added " + item.label);
    }

    private View createGameTouchCatcher() {
        View gameTouchCatcher = new View(this);
        gameTouchCatcher.setClickable(true);
        gameTouchCatcher.setFocusable(false);
        gameTouchCatcher.setSoundEffectsEnabled(false);
        gameTouchCatcher.setOnTouchListener((v, event) -> handleGameMouseTouch(event));
        return gameTouchCatcher;
    }

    private void renderControlOverlay() {
        if (controlOverlayLayer == null) {
            return;
        }
        closeControlConfigPage();
        releaseAllControlKeys();
        controlOverlayLayer.removeAllViews();
        // Keep the empty-area touch target inside the same ViewGroup as the
        // custom controls. Android assigns a second finger inside a ViewGroup
        // branch to that branch's existing touch target; as a sibling behind
        // the control layer, the catcher never saw a second finger while the
        // joystick was already held. As the first child here, controls stay on
        // top while empty-area touches get their own pointer target.
        controlOverlayLayer.addView(createGameTouchCatcher(),
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        if (activeControlPreset == null) {
            return;
        }
        for (ControlItem item : activeControlPreset.items) {
            createControlView(item);
        }
        positionAllControlViews();
        refreshControlVisibility(true);
    }

    private int controlWidthPx(ControlItem item) {
        return dp(Math.max(1, Math.round(clampRange(item.width, 40f, 240f))));
    }

    private int controlHeightPx(ControlItem item) {
        return dp(Math.max(1, Math.round(clampRange(item.height, 32f, 160f))));
    }

    private View createControlView(ControlItem item) {
        TextView view = new TextView(this);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setClickable(true);
        view.setFocusable(true);
        view.setTag(item);
        updateControlView(view, item);
        controlOverlayLayer.addView(view, new FrameLayout.LayoutParams(
                controlWidthPx(item), controlHeightPx(item)));
        view.post(() -> positionControlView(view, item));
        view.setOnTouchListener(createControlTouchListener(item, view));
        return view;
    }

    private void updateControlView(TextView view, ControlItem item) {
        boolean joystick = "joystick".equals(item.type);
        float opacity = clampRange(item.opacity, 0f, 100f);
        float blur = clampRange(item.blur, 0f, 40f);
        int textColor = scaleColorAlpha(item.textColor, opacity);
        if (joystick) {
            view.setText("");
        } else {
            view.setText(buildControlLabelSpannable(item, textColor),
                    TextView.BufferType.SPANNABLE);
        }
        view.setTextColor(textColor);
        ControlShapeDrawable shape = new ControlShapeDrawable(
                scaleColorAlpha(item.backgroundColor, opacity),
                scaleColorAlpha(item.borderColor, opacity),
                dp(Math.round(clampRange(item.cornerRadius, 0f, 60f))),
                dp(2),
                item.borderSides,
                false,
                dp(Math.round(blur)));
        if (joystick) {
            shape.enableJoystickBall(textColor,
                    dp(Math.round(clampRange(item.ballWidth, 12f, 120f))),
                    dp(Math.round(clampRange(item.ballHeight, 12f, 120f))),
                    dp(Math.round(clampRange(item.ballRadius, 0f, 60f))));
        }
        view.setBackground(shape);
        applyControlBlurLayer(view, blur);
        view.setAlpha(1f);
        applyControlVisibility(view, item);
        ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp != null) {
            int width = controlWidthPx(item);
            int height = controlHeightPx(item);
            if (lp.width != width || lp.height != height) {
                lp.width = width;
                lp.height = height;
                view.setLayoutParams(lp);
            }
        }
    }

    private String controlDisplayLabel(ControlItem item) {
        boolean joystick = item != null && "joystick".equals(item.type);
        if (item == null || item.label == null || item.label.trim().isEmpty()) {
            return joystick ? "Joystick" : "Button";
        }
        return item.label;
    }

    private static String plainControlLabel(String raw, String fallback) {
        if (raw == null) {
            return fallback;
        }
        Matcher matcher = CONTROL_SVG_PATTERN.matcher(raw);
        StringBuilder builder = new StringBuilder();
        int last = 0;
        while (matcher.find()) {
            builder.append(raw, last, matcher.start());
            last = matcher.end();
        }
        builder.append(raw, last, raw.length());
        String plain = builder.toString().replaceAll("[\\r\\n\\t]+", " ")
                .replaceAll("\\s{2,}", " ").trim();
        return plain.isEmpty() ? fallback : plain;
    }

    private void updateConfigNamePreview(ControlItem item) {
        if (configNamePreview == null || item == null) {
            return;
        }
        float opacity = clampRange(item.opacity, 0f, 100f);
        float blur = clampRange(item.blur, 0f, 40f);
        int textColor = scaleColorAlpha(item.textColor, opacity);
        boolean joystick = "joystick".equals(item.type);
        if (joystick) {
            configNamePreview.setText("");
        } else {
            configNamePreview.setText(
                    buildControlLabelSpannable(item, textColor),
                    TextView.BufferType.SPANNABLE);
        }
        configNamePreview.setTextColor(textColor);
        float previewScale = joystick ? 0.65f : 1f;
        float previewRadius = joystick
                ? clampRange(item.cornerRadius, 0f, 60f) * previewScale
                : clampRange(item.cornerRadius, 0f, 60f);
        ControlShapeDrawable shape = new ControlShapeDrawable(
                scaleColorAlpha(item.backgroundColor, opacity),
                scaleColorAlpha(item.borderColor, opacity),
                dp(Math.round(previewRadius)),
                dp(2),
                item.borderSides,
                false,
                dp(Math.round(blur)));
        if (joystick) {
            shape.enableJoystickBall(textColor,
                    dp(Math.round(clampRange(item.ballWidth, 12f, 120f) * previewScale)),
                    dp(Math.round(clampRange(item.ballHeight, 12f, 120f) * previewScale)),
                    dp(Math.round(clampRange(item.ballRadius, 0f, 60f) * previewScale)));
            ViewGroup.LayoutParams previewLp = configNamePreview.getLayoutParams();
            if (previewLp != null) {
                int previewWidth = dp(Math.round(
                        clampRange(item.width, 40f, 240f) * previewScale));
                int previewHeight = dp(Math.round(
                        clampRange(item.height, 32f, 160f) * previewScale));
                if (previewLp.width != previewWidth
                        || previewLp.height != previewHeight) {
                    previewLp.width = previewWidth;
                    previewLp.height = previewHeight;
                    configNamePreview.setLayoutParams(previewLp);
                }
            }
        }
        configNamePreview.setBackground(shape);
        applyControlBlurLayer(configNamePreview, blur);
    }

    private CharSequence buildControlLabelSpannable(ControlItem item, int tintColor) {
        String raw = controlDisplayLabel(item);
        SpannableStringBuilder builder = new SpannableStringBuilder();
        Matcher matcher = CONTROL_SVG_PATTERN.matcher(raw);
        int last = 0;
        while (matcher.find()) {
            if (matcher.start() > last) {
                builder.append(raw, last, matcher.start());
            }
            String tokenName = matcher.group(1);
            SvgVector vector = null;
            if (matcher.group(0).regionMatches(true, 0, "<svg", 0, 4)) {
                vector = getSvgVector(matcher.group(0));
            } else if (tokenName != null) {
                String markup = getBuiltInControlSvgMarkup(tokenName);
                if (markup != null) {
                    vector = getSvgVector(markup);
                }
            }
            if (vector != null) {
                int placeholderStart = builder.length();
                builder.append("\uFFFC");
                builder.setSpan(new SvgReplacementSpan(vector, tintColor),
                        placeholderStart, builder.length(),
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (tokenName != null) {
                builder.append(matcher.group(0));
            }
            last = matcher.end();
        }
        if (last < raw.length()) {
            builder.append(raw, last, raw.length());
        }
        if (builder.length() == 0) {
            builder.append(controlDisplayLabel(item));
        }
        return builder;
    }

    private View findControlView(ControlItem item) {
        if (controlOverlayLayer == null || item == null) {
            return null;
        }
        for (int i = 0; i < controlOverlayLayer.getChildCount(); i++) {
            View child = controlOverlayLayer.getChildAt(i);
            if (child != null && child.getTag() == item) {
                return child;
            }
        }
        return null;
    }

    private void refreshControlItemViews(ControlItem item) {
        View actual = findControlView(item);
        if (actual instanceof TextView) {
            updateControlView((TextView) actual, item);
            positionControlView(actual, item);
        }
        if (item != null && configControlItem == item) {
            updateConfigNamePreview(item);
        }
    }

    private void positionAllControlViews() {
        if (controlOverlayLayer == null) {
            return;
        }
        for (int i = 0; i < controlOverlayLayer.getChildCount(); i++) {
            View child = controlOverlayLayer.getChildAt(i);
            if (child != null && child.getTag() instanceof ControlItem) {
                positionControlView(child, (ControlItem) child.getTag());
            }
        }
    }

    private boolean shouldShowControl(ControlItem item, boolean inWorld) {
        if (item == null) {
            return true;
        }
        return inWorld ? item.showInGame : item.showOutGame;
    }

    private void applyControlVisibility(View view, ControlItem item) {
        if (view == null || item == null) {
            return;
        }
        boolean visible = !hudEditorActive
                && (controlEditorActive || shouldShowControl(item, controlInWorld));
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void refreshControlVisibility(boolean force) {
        if (controlOverlayLayer == null) {
            return;
        }
        boolean inWorld = isGameplayInputMode();
        if (!force && inWorld == controlInWorld) {
            return;
        }
        boolean changed = inWorld != controlInWorld;
        controlInWorld = inWorld;
        boolean hidControl = false;
        for (int i = 0; i < controlOverlayLayer.getChildCount(); i++) {
            View child = controlOverlayLayer.getChildAt(i);
            if (child == null || !(child.getTag() instanceof ControlItem)) {
                continue;
            }
            ControlItem item = (ControlItem) child.getTag();
            boolean visible = !hudEditorActive
                    && (controlEditorActive || shouldShowControl(item, inWorld));
            child.setVisibility(visible ? View.VISIBLE : View.GONE);
            if (!visible) {
                hidControl = true;
            }
        }
        if (changed || hidControl) {
            releaseAllControlKeys();
        }
    }

    private void positionControlView(View view, ControlItem item) {
        if (controlOverlayLayer == null || view == null || item == null) {
            return;
        }
        int layerWidth = controlOverlayLayer.getWidth();
        int layerHeight = controlOverlayLayer.getHeight();
        if (layerWidth <= 0) {
            layerWidth = getResources().getDisplayMetrics().widthPixels;
        }
        if (layerHeight <= 0) {
            layerHeight = getResources().getDisplayMetrics().heightPixels;
        }
        float maxX = Math.max(0f, layerWidth - controlWidthPx(item));
        float maxY = Math.max(0f, layerHeight - controlHeightPx(item));
        view.setX(clamp01(item.x) * maxX);
        view.setY(clamp01(item.y) * maxY);
    }

    private static final class ControlShapeDrawable extends Drawable {
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ballPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float radiusPx;
        private final float borderWidthPx;
        private final int borderSides;
        private final boolean oval;
        private final float blurPx;
        private final BlurMaskFilter blurFilter;
        private boolean joystickBall;
        private float ballWidthPx;
        private float ballHeightPx;
        private float ballRadiusPx;
        private float ballOffsetX;
        private float ballOffsetY;

        ControlShapeDrawable(int fillColor, int borderColor, float radiusPx,
                float borderWidthPx, int borderSides, boolean oval,
                float blurPx) {
            this.radiusPx = radiusPx;
            this.borderWidthPx = borderWidthPx;
            this.borderSides = borderSides & CONTROL_BORDER_ALL;
            this.oval = oval;
            this.blurPx = blurPx;
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(fillColor);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setColor(borderColor);
            borderPaint.setStrokeWidth(borderWidthPx);
            borderPaint.setStrokeJoin(Paint.Join.ROUND);
            borderPaint.setStrokeCap(Paint.Cap.ROUND);
            ballPaint.setStyle(Paint.Style.FILL);
            if (blurPx > 0f) {
                blurFilter = new BlurMaskFilter(blurPx,
                        BlurMaskFilter.Blur.NORMAL);
                fillPaint.setMaskFilter(blurFilter);
                borderPaint.setMaskFilter(blurFilter);
                ballPaint.setMaskFilter(blurFilter);
            } else {
                blurFilter = null;
            }
        }

        void enableJoystickBall(int color, float widthPx, float heightPx,
                float radiusPx) {
            joystickBall = true;
            ballPaint.setColor(color);
            ballWidthPx = Math.max(1f, widthPx);
            ballHeightPx = Math.max(1f, heightPx);
            ballRadiusPx = Math.max(0f, radiusPx);
        }

        void setJoystickBallOffset(float nx, float ny) {
            ballOffsetX = Math.max(-1f, Math.min(1f, nx));
            ballOffsetY = Math.max(-1f, Math.min(1f, ny));
            invalidateSelf();
        }

        private void drawJoystickBall(Canvas canvas, Rect bounds) {
            if (!joystickBall) {
                return;
            }
            float centerX = bounds.exactCenterX();
            float centerY = bounds.exactCenterY();
            float ballWidth = Math.min(ballWidthPx, bounds.width());
            float ballHeight = Math.min(ballHeightPx, bounds.height());
            float halfWidth = Math.max(1f, ballWidth * 0.5f);
            float halfHeight = Math.max(1f, ballHeight * 0.5f);
            float maxOffsetX = Math.max(0f,
                    bounds.width() * 0.5f - halfWidth - borderWidthPx);
            float maxOffsetY = Math.max(0f,
                    bounds.height() * 0.5f - halfHeight - borderWidthPx);
            float ballX = centerX + ballOffsetX * maxOffsetX;
            float ballY = centerY + ballOffsetY * maxOffsetY;
            RectF ballRect = new RectF(ballX - halfWidth, ballY - halfHeight,
                    ballX + halfWidth, ballY + halfHeight);
            float radius = Math.min(ballRadiusPx,
                    Math.min(ballWidth, ballHeight) * 0.5f);
            canvas.drawRoundRect(ballRect, radius, radius, ballPaint);
            if (borderSides != 0 && borderWidthPx > 0f
                    && Color.alpha(borderPaint.getColor()) != 0) {
                RectF borderRect = new RectF(ballRect);
                borderRect.inset(borderWidthPx / 2f, borderWidthPx / 2f);
                float borderRadius = Math.max(0f,
                        radius - borderWidthPx / 2f);
                canvas.drawRoundRect(borderRect, borderRadius, borderRadius,
                        borderPaint);
            }
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.width() <= 0 || bounds.height() <= 0) {
                return;
            }
            RectF rect = new RectF(bounds);
            if (oval) {
                canvas.drawOval(rect, fillPaint);
                if (borderSides != 0 && borderWidthPx > 0f
                        && Color.alpha(borderPaint.getColor()) != 0) {
                    rect.inset(borderWidthPx / 2f, borderWidthPx / 2f);
                    canvas.drawOval(rect, borderPaint);
                }
                drawJoystickBall(canvas, bounds);
                return;
            }
            float radius = Math.min(radiusPx,
                    Math.min(rect.width(), rect.height()) / 2f);
            if (radius > 0f) {
                canvas.drawRoundRect(rect, radius, radius, fillPaint);
            } else {
                canvas.drawRect(rect, fillPaint);
            }
            if (borderSides != 0 && borderWidthPx > 0f
                    && Color.alpha(borderPaint.getColor()) != 0) {
                rect.inset(borderWidthPx / 2f, borderWidthPx / 2f);
                if (borderSides == CONTROL_BORDER_ALL) {
                    if (radius > 0f) {
                        canvas.drawRoundRect(rect, radius, radius, borderPaint);
                    } else {
                        canvas.drawRect(rect, borderPaint);
                    }
                } else {
                    float clippedRadius = Math.min(radius,
                            Math.min(rect.width(), rect.height()) / 2f);
                    float span = clippedRadius + borderWidthPx;
                    if ((borderSides & CONTROL_BORDER_TOP) != 0) {
                        canvas.save();
                        canvas.clipRect(bounds.left, bounds.top, bounds.right,
                                bounds.top + span);
                        drawBorderPath(canvas, rect, clippedRadius);
                        canvas.restore();
                    }
                    if ((borderSides & CONTROL_BORDER_RIGHT) != 0) {
                        canvas.save();
                        canvas.clipRect(bounds.right - span, bounds.top,
                                bounds.right, bounds.bottom);
                        drawBorderPath(canvas, rect, clippedRadius);
                        canvas.restore();
                    }
                    if ((borderSides & CONTROL_BORDER_BOTTOM) != 0) {
                        canvas.save();
                        canvas.clipRect(bounds.left, bounds.bottom - span,
                                bounds.right, bounds.bottom);
                        drawBorderPath(canvas, rect, clippedRadius);
                        canvas.restore();
                    }
                    if ((borderSides & CONTROL_BORDER_LEFT) != 0) {
                        canvas.save();
                        canvas.clipRect(bounds.left, bounds.top,
                                bounds.left + span, bounds.bottom);
                        drawBorderPath(canvas, rect, clippedRadius);
                        canvas.restore();
                    }
                }
            }
            drawJoystickBall(canvas, bounds);
        }

        private void drawBorderPath(Canvas canvas, RectF rect, float radius) {
            if (radius > 0f) {
                canvas.drawRoundRect(rect, radius, radius, borderPaint);
            } else {
                canvas.drawRect(rect, borderPaint);
            }
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            borderPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
            borderPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static final class SvgShape {
        final Path path;
        final int fillColor;
        final int strokeColor;
        final float strokeWidth;
        final Paint.Cap cap;
        final Paint.Join join;

        SvgShape(Path path, int fillColor, int strokeColor, float strokeWidth,
                Paint.Cap cap, Paint.Join join) {
            this.path = path;
            this.fillColor = fillColor;
            this.strokeColor = strokeColor;
            this.strokeWidth = strokeWidth;
            this.cap = cap;
            this.join = join;
        }
    }

    private static final class SvgVector {
        final float minX;
        final float minY;
        final float width;
        final float height;
        final ArrayList<SvgShape> shapes;

        SvgVector(float minX, float minY, float width, float height,
                ArrayList<SvgShape> shapes) {
            this.minX = minX;
            this.minY = minY;
            this.width = Math.max(1f, width);
            this.height = Math.max(1f, height);
            this.shapes = shapes;
        }
    }

    private static final class SvgStyle {
        int fillColor = 0xFF000000;
        int strokeColor = 0x00000000;
        float strokeWidth = 1f;
        Paint.Cap cap = Paint.Cap.BUTT;
        Paint.Join join = Paint.Join.MITER;

        SvgStyle() {
        }

        SvgStyle(SvgStyle other) {
            if (other != null) {
                fillColor = other.fillColor;
                strokeColor = other.strokeColor;
                strokeWidth = other.strokeWidth;
                cap = other.cap;
                join = other.join;
            }
        }

        void apply(XmlPullParser parser, Map<String, String> style) {
            String fill = svgAttr(parser, style, "fill");
            if (fill != null) {
                fillColor = parseSvgColor(fill);
            }
            String stroke = svgAttr(parser, style, "stroke");
            if (stroke != null) {
                strokeColor = parseSvgColor(stroke);
            }
            String width = svgAttr(parser, style, "stroke-width");
            if (width != null) {
                float parsed = parseSvgLength(width, Float.NaN);
                if (!Float.isNaN(parsed) && parsed >= 0f) {
                    strokeWidth = parsed;
                }
            }
            String lineCap = svgAttr(parser, style, "stroke-linecap");
            if (lineCap != null) {
                String value = lineCap.toLowerCase(Locale.ROOT);
                cap = value.equals("round") ? Paint.Cap.ROUND
                        : value.equals("square") ? Paint.Cap.SQUARE : Paint.Cap.BUTT;
            }
            String lineJoin = svgAttr(parser, style, "stroke-linejoin");
            if (lineJoin != null) {
                String value = lineJoin.toLowerCase(Locale.ROOT);
                join = value.equals("round") ? Paint.Join.ROUND
                        : value.equals("bevel") ? Paint.Join.BEVEL : Paint.Join.MITER;
            }
            String opacity = svgAttr(parser, style, "opacity");
            if (opacity != null) {
                float value = parseSvgLength(opacity, 1f);
                int alpha = Math.max(0, Math.min(255, Math.round(value * 255f)));
                if (fillColor != 0 && fillColor != SVG_COLOR_CURRENT) {
                    fillColor = (fillColor & 0x00FFFFFF) | (alpha << 24);
                }
                if (strokeColor != 0 && strokeColor != SVG_COLOR_CURRENT) {
                    strokeColor = (strokeColor & 0x00FFFFFF) | (alpha << 24);
                }
            }
        }
    }

    private static final class SvgReplacementSpan extends ReplacementSpan {
        private final SvgVector vector;
        private final int tintColor;

        SvgReplacementSpan(SvgVector vector, int tintColor) {
            this.vector = vector;
            this.tintColor = tintColor;
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end,
                Paint.FontMetricsInt fm) {
            int textSize = Math.max(1, Math.round(paint.getTextSize()));
            int size = Math.max(1, Math.round(textSize * 1.35f));
            if (fm != null) {
                fm.ascent = Math.min(fm.ascent, -Math.round(size * 0.82f));
                fm.descent = Math.max(fm.descent, Math.round(size * 0.18f));
            }
            return size + Math.max(2, Math.round(textSize * 0.15f));
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end,
                float x, int top, int y, int bottom, Paint paint) {
            int textSize = Math.max(1, Math.round(paint.getTextSize()));
            int size = Math.max(1, Math.round(textSize * 1.35f));
            float centerY = y + (paint.ascent() + paint.descent()) / 2f;
            RectF bounds = new RectF(x, centerY - size * 0.5f,
                    x + size, centerY + size * 0.5f);
            drawSvgVector(canvas, vector, bounds, tintColor);
        }
    }

    private static final class SvgDrawable extends Drawable {
        private final SvgVector vector;
        private final int tintColor;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        SvgDrawable(SvgVector vector, int tintColor) {
            this.vector = vector;
            this.tintColor = tintColor;
        }

        @Override
        public void draw(Canvas canvas) {
            drawSvgVector(canvas, vector, new RectF(getBounds()), tintColor);
        }

        @Override
        public int getIntrinsicWidth() {
            return 24;
        }

        @Override
        public int getIntrinsicHeight() {
            return 24;
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private void loadBuiltInControlSvgs() {
        if (controlSvgsLoaded) {
            return;
        }
        controlSvgsLoaded = true;
        try {
            AssetManager assets = getApplicationContext().getAssets();
            String[] files = assets.list("control_svgs");
            if (files == null) {
                return;
            }
            ArrayList<String> sorted = new ArrayList<>(Arrays.asList(files));
            Collections.sort(sorted);
            for (String file : sorted) {
                if (file == null || !file.toLowerCase(Locale.ROOT).endsWith(".svg")) {
                    continue;
                }
                String name = file.substring(0, file.length() - 4)
                        .toLowerCase(Locale.ROOT);
                try (InputStream input = assets.open("control_svgs/" + file)) {
                    ByteArrayOutputStream output = new ByteArrayOutputStream();
                    byte[] buffer = new byte[4096];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                    controlSvgMarkup.put(name,
                            new String(output.toByteArray(), StandardCharsets.UTF_8));
                    controlSvgNames.add(name);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to load control SVG assets", error);
        }
    }

    private ArrayList<String> getBuiltInControlSvgNames() {
        loadBuiltInControlSvgs();
        return controlSvgNames;
    }

    private String getBuiltInControlSvgMarkup(String name) {
        if (name == null) {
            return null;
        }
        loadBuiltInControlSvgs();
        return controlSvgMarkup.get(name.trim().toLowerCase(Locale.ROOT));
    }

    private static SvgVector getSvgVector(String markup) {
        if (markup == null) {
            return null;
        }
        String key = markup.trim();
        if (key.isEmpty()) {
            return null;
        }
        SvgVector cached = svgVectorCache.get(key);
        if (cached != null) {
            return cached;
        }
        SvgVector parsed = parseSvg(key);
        if (parsed != null) {
            if (svgVectorCache.size() > 128) {
                svgVectorCache.clear();
            }
            svgVectorCache.put(key, parsed);
        }
        return parsed;
    }

    private static String svgAttr(XmlPullParser parser, Map<String, String> style,
            String name) {
        String value = parser.getAttributeValue(null, name);
        if (value == null) {
            value = parser.getAttributeValue(null, name.toLowerCase(Locale.ROOT));
        }
        if (value == null && style != null) {
            value = style.get(name.toLowerCase(Locale.ROOT));
        }
        return value == null ? null : value.trim();
    }

    private static Map<String, String> parseSvgStyleMap(XmlPullParser parser) {
        String raw = parser.getAttributeValue(null, "style");
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        HashMap<String, String> map = new HashMap<>();
        String[] declarations = raw.split(";");
        for (String declaration : declarations) {
            int colon = declaration.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = declaration.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = declaration.substring(colon + 1).trim();
            if (!key.isEmpty() && !value.isEmpty()) {
                map.put(key, value);
            }
        }
        return map.isEmpty() ? null : map;
    }

    private static float parseSvgLength(String raw, float fallback) {
        if (raw == null) {
            return fallback;
        }
        Matcher matcher = Pattern.compile(
                "[-+]?(?:\\d*\\.\\d+|\\d+\\.?)(?:[eE][-+]?\\d+)?")
                .matcher(raw);
        if (!matcher.find()) {
            return fallback;
        }
        try {
            return Float.parseFloat(matcher.group());
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static float[] parseSvgNumbers(String raw, int expectedMin) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String[] parts = trimmed.split("[\\s,]+");
        ArrayList<Float> values = new ArrayList<>();
        for (String part : parts) {
            try {
                values.add(Float.parseFloat(part));
            } catch (Throwable ignored) {
            }
        }
        if (values.isEmpty() || (expectedMin > 0 && values.size() < expectedMin)) {
            return null;
        }
        float[] result = new float[values.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.get(i);
        }
        return result;
    }

    private static int parseSvgColor(String raw) {
        if (raw == null) {
            return 0x00000000;
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.equals("none") || value.equals("transparent")) {
            return 0x00000000;
        }
        if (value.equals("currentcolor")) {
            return SVG_COLOR_CURRENT;
        }
        if (value.startsWith("#")) {
            String hex = value.substring(1);
            try {
                if (hex.length() == 3) {
                    int r = Integer.parseInt(hex.substring(0, 1), 16) * 17;
                    int g = Integer.parseInt(hex.substring(1, 2), 16) * 17;
                    int b = Integer.parseInt(hex.substring(2, 3), 16) * 17;
                    return 0xFF000000 | (r << 16) | (g << 8) | b;
                }
                if (hex.length() == 4) {
                    int r = Integer.parseInt(hex.substring(0, 1), 16) * 17;
                    int g = Integer.parseInt(hex.substring(1, 2), 16) * 17;
                    int b = Integer.parseInt(hex.substring(2, 3), 16) * 17;
                    int a = Integer.parseInt(hex.substring(3, 4), 16) * 17;
                    return (a << 24) | (r << 16) | (g << 8) | b;
                }
                if (hex.length() == 6) {
                    return 0xFF000000 | Integer.parseInt(hex, 16);
                }
                if (hex.length() == 8) {
                    long parsed = Long.parseLong(hex, 16);
                    int r = (int) ((parsed >> 24) & 0xFF);
                    int g = (int) ((parsed >> 16) & 0xFF);
                    int b = (int) ((parsed >> 8) & 0xFF);
                    int a = (int) (parsed & 0xFF);
                    return (a << 24) | (r << 16) | (g << 8) | b;
                }
            } catch (Throwable ignored) {
            }
            return 0xFF000000;
        }
        if (value.startsWith("rgb")) {
            int open = value.indexOf('(');
            int close = value.lastIndexOf(')');
            if (open > 0 && close > open) {
                String[] parts = value.substring(open + 1, close).split(",");
                try {
                    int r = Math.max(0, Math.min(255,
                            Math.round(Float.parseFloat(parts[0].trim()) * (
                                    parts[0].contains("%") ? 2.55f : 1f))));
                    int g = Math.max(0, Math.min(255,
                            Math.round(Float.parseFloat(parts[1].trim()) * (
                                    parts[1].contains("%") ? 2.55f : 1f))));
                    int b = Math.max(0, Math.min(255,
                            Math.round(Float.parseFloat(parts[2].trim()) * (
                                    parts[2].contains("%") ? 2.55f : 1f))));
                    int a = 255;
                    if (parts.length >= 4) {
                        String alphaPart = parts[3].trim();
                        float alpha = Float.parseFloat(alphaPart);
                        if (alphaPart.contains("%")) {
                            alpha /= 100f;
                        }
                        a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
                    }
                    return (a << 24) | (r << 16) | (g << 8) | b;
                } catch (Throwable ignored) {
                }
            }
            return 0xFF000000;
        }
        if (value.equals("white")) return 0xFFFFFFFF;
        if (value.equals("black")) return 0xFF000000;
        if (value.equals("red")) return 0xFFFF0000;
        if (value.equals("green")) return 0xFF008000;
        if (value.equals("blue")) return 0xFF0000FF;
        if (value.equals("yellow")) return 0xFFFFFF00;
        if (value.equals("orange")) return 0xFFFFA500;
        if (value.equals("purple")) return 0xFF800080;
        if (value.equals("cyan") || value.equals("aqua")) return 0xFF00FFFF;
        if (value.equals("magenta") || value.equals("fuchsia")) return 0xFFFF00FF;
        if (value.equals("gray") || value.equals("grey")) return 0xFF808080;
        return 0xFF000000;
    }

    private static Path buildSvgShapePath(String tag, XmlPullParser parser,
            Map<String, String> style) {
        try {
            if (tag.equals("path")) {
                String d = svgAttr(parser, style, "d");
                if (d == null || d.trim().isEmpty()) {
                    return null;
                }
                return PathParser.createPathFromPathData(d);
            }
            if (tag.equals("circle")) {
                float cx = parseSvgLength(svgAttr(parser, style, "cx"), 0f);
                float cy = parseSvgLength(svgAttr(parser, style, "cy"), 0f);
                float r = parseSvgLength(svgAttr(parser, style, "r"), 0f);
                if (r <= 0f) {
                    return null;
                }
                Path path = new Path();
                path.addCircle(cx, cy, r, Path.Direction.CW);
                return path;
            }
            if (tag.equals("ellipse")) {
                float cx = parseSvgLength(svgAttr(parser, style, "cx"), 0f);
                float cy = parseSvgLength(svgAttr(parser, style, "cy"), 0f);
                float rx = parseSvgLength(svgAttr(parser, style, "rx"), 0f);
                float ry = parseSvgLength(svgAttr(parser, style, "ry"), 0f);
                if (rx <= 0f || ry <= 0f) {
                    return null;
                }
                Path path = new Path();
                path.addOval(new RectF(cx - rx, cy - ry, cx + rx, cy + ry),
                        Path.Direction.CW);
                return path;
            }
            if (tag.equals("rect")) {
                float x = parseSvgLength(svgAttr(parser, style, "x"), 0f);
                float y = parseSvgLength(svgAttr(parser, style, "y"), 0f);
                float width = parseSvgLength(svgAttr(parser, style, "width"), 0f);
                float height = parseSvgLength(svgAttr(parser, style, "height"), 0f);
                if (width <= 0f || height <= 0f) {
                    return null;
                }
                float rx = parseSvgLength(svgAttr(parser, style, "rx"), 0f);
                float ry = parseSvgLength(svgAttr(parser, style, "ry"), rx);
                if (rx <= 0f && ry > 0f) {
                    rx = ry;
                }
                Path path = new Path();
                if (rx > 0f || ry > 0f) {
                    path.addRoundRect(new RectF(x, y, x + width, y + height),
                            Math.max(0f, rx), Math.max(0f, ry), Path.Direction.CW);
                } else {
                    path.addRect(x, y, x + width, y + height, Path.Direction.CW);
                }
                return path;
            }
            if (tag.equals("line")) {
                float x1 = parseSvgLength(svgAttr(parser, style, "x1"), 0f);
                float y1 = parseSvgLength(svgAttr(parser, style, "y1"), 0f);
                float x2 = parseSvgLength(svgAttr(parser, style, "x2"), 0f);
                float y2 = parseSvgLength(svgAttr(parser, style, "y2"), 0f);
                Path path = new Path();
                path.moveTo(x1, y1);
                path.lineTo(x2, y2);
                return path;
            }
            if (tag.equals("polyline") || tag.equals("polygon")) {
                String pointsRaw = svgAttr(parser, style, "points");
                if (pointsRaw == null) {
                    return null;
                }
                float[] points = parseSvgNumbers(pointsRaw, 4);
                if (points == null || points.length < 4) {
                    return null;
                }
                Path path = new Path();
                path.moveTo(points[0], points[1]);
                for (int i = 2; i + 1 < points.length; i += 2) {
                    path.lineTo(points[i], points[i + 1]);
                }
                if (tag.equals("polygon")) {
                    path.close();
                }
                return path;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void applySvgTransform(Matrix matrix, String transform) {
        if (matrix == null || transform == null) {
            return;
        }
        Matcher matcher = SVG_TRANSFORM_PATTERN.matcher(transform);
        while (matcher.find()) {
            String type = matcher.group(1).toLowerCase(Locale.ROOT);
            float[] values = parseSvgNumbers(matcher.group(2), 1);
            if (values == null) {
                continue;
            }
            if (type.equals("translate")) {
                matrix.preTranslate(values[0], values.length > 1 ? values[1] : 0f);
            } else if (type.equals("scale")) {
                matrix.preScale(values[0], values.length > 1 ? values[1] : values[0]);
            } else if (type.equals("rotate")) {
                if (values.length >= 3) {
                    matrix.preRotate(values[0], values[1], values[2]);
                } else {
                    matrix.preRotate(values[0]);
                }
            } else if (type.equals("skewx") || type.equals("skewy")) {
                // Skew is rare in control icons; keep the transform simple.
            }
        }
    }

    private static SvgVector parseSvg(String markup) {
        try {
            XmlPullParser parser = Xml.newPullParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            parser.setInput(new StringReader(markup));
            ArrayList<SvgShape> shapes = new ArrayList<>();
            ArrayList<SvgStyle> styleStack = new ArrayList<>();
            ArrayList<Matrix> matrixStack = new ArrayList<>();
            SvgStyle currentStyle = new SvgStyle();
            Matrix currentMatrix = new Matrix();
            float minX = 0f;
            float minY = 0f;
            float viewWidth = 24f;
            float viewHeight = 24f;
            int skipDepth = 0;
            int event = parser.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    String tag = parser.getName() == null ? ""
                            : parser.getName().toLowerCase(Locale.ROOT);
                    if (skipDepth > 0) {
                        skipDepth++;
                        event = parser.next();
                        continue;
                    }
                    if (tag.equals("defs") || tag.equals("lineargradient")
                            || tag.equals("radialgradient") || tag.equals("clippath")
                            || tag.equals("mask") || tag.equals("style")) {
                        skipDepth = 1;
                        event = parser.next();
                        continue;
                    }
                    if (tag.equals("svg")) {
                        String viewBox = svgAttr(parser, null, "viewBox");
                        float[] box = parseSvgNumbers(viewBox, 4);
                        if (box != null && box[2] > 0f && box[3] > 0f) {
                            minX = box[0];
                            minY = box[1];
                            viewWidth = box[2];
                            viewHeight = box[3];
                        } else {
                            float width = parseSvgLength(
                                    svgAttr(parser, null, "width"), 0f);
                            float height = parseSvgLength(
                                    svgAttr(parser, null, "height"), 0f);
                            if (width > 0f && height > 0f) {
                                viewWidth = width;
                                viewHeight = height;
                            }
                        }
                    } else if (tag.equals("g")) {
                        styleStack.add(new SvgStyle(currentStyle));
                        matrixStack.add(new Matrix(currentMatrix));
                        Map<String, String> styleMap = parseSvgStyleMap(parser);
                        currentStyle.apply(parser, styleMap);
                        String transform = svgAttr(parser, styleMap, "transform");
                        if (transform != null) {
                            applySvgTransform(currentMatrix, transform);
                        }
                    } else if (tag.equals("path") || tag.equals("circle")
                            || tag.equals("ellipse") || tag.equals("rect")
                            || tag.equals("line") || tag.equals("polyline")
                            || tag.equals("polygon")) {
                        Map<String, String> styleMap = parseSvgStyleMap(parser);
                        SvgStyle shapeStyle = new SvgStyle(currentStyle);
                        shapeStyle.apply(parser, styleMap);
                        Path path = buildSvgShapePath(tag, parser, styleMap);
                        if (path != null) {
                            String transform = svgAttr(parser, styleMap, "transform");
                            Matrix matrix = new Matrix(currentMatrix);
                            if (transform != null) {
                                applySvgTransform(matrix, transform);
                            }
                            path.transform(matrix);
                            shapes.add(new SvgShape(path, shapeStyle.fillColor,
                                    shapeStyle.strokeColor, shapeStyle.strokeWidth,
                                    shapeStyle.cap, shapeStyle.join));
                        }
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    String tag = parser.getName() == null ? ""
                            : parser.getName().toLowerCase(Locale.ROOT);
                    if (skipDepth > 0) {
                        skipDepth--;
                        event = parser.next();
                        continue;
                    }
                    if (tag.equals("g") && !styleStack.isEmpty()) {
                        currentStyle = styleStack.remove(styleStack.size() - 1);
                        currentMatrix = matrixStack.remove(matrixStack.size() - 1);
                    }
                }
                event = parser.next();
            }
            if (shapes.isEmpty()) {
                return null;
            }
            return new SvgVector(minX, minY, viewWidth, viewHeight, shapes);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void drawSvgVector(Canvas canvas, SvgVector vector, RectF bounds,
            int tintColor) {
        if (canvas == null || vector == null || bounds == null
                || bounds.width() <= 0f || bounds.height() <= 0f) {
            return;
        }
        float scale = Math.min(bounds.width() / vector.width,
                bounds.height() / vector.height);
        if (scale <= 0f) {
            return;
        }
        float drawWidth = vector.width * scale;
        float drawHeight = vector.height * scale;
        float left = bounds.left + (bounds.width() - drawWidth) * 0.5f;
        float top = bounds.top + (bounds.height() - drawHeight) * 0.5f;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        canvas.save();
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        canvas.translate(-vector.minX, -vector.minY);
        for (SvgShape shape : vector.shapes) {
            if (shape.path == null) {
                continue;
            }
            int fill = shape.fillColor == SVG_COLOR_CURRENT
                    ? tintColor : shape.fillColor;
            int stroke = shape.strokeColor == SVG_COLOR_CURRENT
                    ? tintColor : shape.strokeColor;
            if (Color.alpha(fill) != 0) {
                paint.reset();
                paint.setAntiAlias(true);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(fill);
                canvas.drawPath(shape.path, paint);
            }
            if (Color.alpha(stroke) != 0 && shape.strokeWidth > 0f) {
                paint.reset();
                paint.setAntiAlias(true);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(stroke);
                paint.setStrokeWidth(shape.strokeWidth);
                paint.setStrokeCap(shape.cap);
                paint.setStrokeJoin(shape.join);
                canvas.drawPath(shape.path, paint);
            }
        }
        canvas.restore();
    }

    private View.OnTouchListener createControlTouchListener(ControlItem item, View view) {
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        return new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private float startX;
            private float startY;
            private boolean moved;
            private int sequenceToken;
            private boolean fingerDown;
            private boolean pulseKeyDown;
            private boolean holdKeyDown;
            private boolean autoKeyDown;
            private boolean clickLoopActive;
            private final Set<Integer> activeJoystickKeys = new HashSet<>();
            private final ArrayList<Runnable> pendingKeyActions = new ArrayList<>();
            private int keyActionToken;

            private void cancelPendingKeyActions() {
                keyActionToken++;
                for (Runnable runnable : pendingKeyActions) {
                    controlClickHandler.removeCallbacks(runnable);
                }
                pendingKeyActions.clear();
            }

            private int bindingMaxDelay() {
                ensureKeyBindings(item);
                int max = 0;
                for (ControlKeyBinding binding : item.keys) {
                    if (binding != null && binding.keyCode != 0) {
                        max = Math.max(max, Math.max(0, binding.delayMs));
                    }
                }
                return max;
            }

            private void pressItemKeys() {
                cancelPendingKeyActions();
                final int token = keyActionToken;
                ensureKeyBindings(item);
                for (ControlKeyBinding binding : item.keys) {
                    if (binding == null || binding.keyCode == 0) {
                        continue;
                    }
                    final int keyCode = binding.keyCode;
                    final int delay = Math.max(0, binding.delayMs);
                    if (delay <= 0) {
                        setControlKeyHeld(keyCode, true);
                    } else {
                        final Runnable action = () -> {
                            if (token == keyActionToken) {
                                setControlKeyHeld(keyCode, true);
                            }
                        };
                        pendingKeyActions.add(action);
                        controlClickHandler.postDelayed(action, delay);
                    }
                }
            }

            private void releaseItemKeys() {
                cancelPendingKeyActions();
                ensureKeyBindings(item);
                for (ControlKeyBinding binding : item.keys) {
                    if (binding != null && binding.keyCode != 0) {
                        setControlKeyHeld(binding.keyCode, false);
                    }
                }
            }

            private void releaseHold() {
                if (holdKeyDown) {
                    holdKeyDown = false;
                    releaseItemKeys();
                }
            }

            private void toggleHold() {
                if (holdKeyDown) {
                    releaseHold();
                } else if (hasControlKeys(item)) {
                    holdKeyDown = true;
                    pressItemKeys();
                }
            }

            private void releaseAuto() {
                if (autoKeyDown) {
                    autoKeyDown = false;
                    releaseItemKeys();
                }
            }

            private void pulseDown() {
                if (!hasControlKeys(item) || pulseKeyDown) {
                    return;
                }
                pulseKeyDown = true;
                pressItemKeys();
            }

            private void pulseUp() {
                if (!pulseKeyDown) {
                    return;
                }
                pulseKeyDown = false;
                releaseItemKeys();
            }

            private void stopPulseSequence() {
                sequenceToken++;
                if (pulseKeyDown) {
                    pulseKeyDown = false;
                    releaseItemKeys();
                }
            }

            private boolean isPulseActive(int token, int generation) {
                return token == sequenceToken
                        && generation == controlPulseGeneration;
            }

            private void postPulseStep(final int token, final int generation,
                    long delay, final Runnable action) {
                controlClickHandler.postDelayed(() -> {
                    if (!isPulseActive(token, generation)) {
                        return;
                    }
                    action.run();
                }, delay);
            }

            private void scheduleNextCycle(final int token, final int generation,
                    final boolean doubleClick, final boolean latched,
                    final int duration, final int gap) {
                if (latched ? !clickLoopActive : !fingerDown) {
                    return;
                }
                postPulseStep(token, generation, gap, () -> {
                    if (latched ? !clickLoopActive : !fingerDown) {
                        return;
                    }
                    beginPulseCycle(token, generation, doubleClick,
                            true, latched, duration, gap);
                });
            }

            private void beginPulseCycle(final int token, final int generation,
                    final boolean doubleClick, final boolean repeat,
                    final boolean latched, final int duration, final int gap) {
                if (!isPulseActive(token, generation)) {
                    return;
                }
                if (repeat && (latched ? !clickLoopActive : !fingerDown)) {
                    return;
                }
                final int activeDuration = duration + bindingMaxDelay();
                pulseDown();
                if (doubleClick) {
                    postPulseStep(token, generation, activeDuration, () -> {
                        pulseUp();
                        postPulseStep(token, generation, gap, () -> {
                            pulseDown();
                            postPulseStep(token, generation, activeDuration, () -> {
                                pulseUp();
                                if (repeat) {
                                    scheduleNextCycle(token, generation, true,
                                            latched, duration, gap);
                                }
                            });
                        });
                    });
                } else {
                    postPulseStep(token, generation, activeDuration, () -> {
                        pulseUp();
                        if (repeat) {
                            scheduleNextCycle(token, generation, false,
                                    latched, duration, gap);
                        }
                    });
                }
            }

            private void startPulse(boolean doubleClick, boolean repeat,
                    boolean latched) {
                stopPulseSequence();
                if (!hasControlKeys(item)) {
                    clickLoopActive = false;
                    return;
                }
                final int token = sequenceToken;
                final int generation = controlPulseGeneration;
                final int duration = Math.max(10,
                        Math.min(5000, item.clickDurationMs));
                final int gap = Math.max(40,
                        Math.min(150, Math.max(50, duration / 2)));
                beginPulseCycle(token, generation, doubleClick, repeat,
                        latched, duration, gap);
            }

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (!controlEditorActive) {
                    if ("joystick".equals(item.type)) {
                        return handleJoystickTouch(
                                v, event, item, activeJoystickKeys);
                    }
                    int action = event.getActionMasked();
                    int modes = normalizeControlActionModes(item.actionModes);
                    boolean auto = (modes & CONTROL_ACTION_AUTO) != 0;
                    boolean hold = (modes & CONTROL_ACTION_HOLD) != 0;
                    boolean click = (modes & CONTROL_ACTION_CLICK) != 0;
                    boolean doubleClick =
                            (modes & CONTROL_ACTION_DOUBLE) != 0;
                    if (action == MotionEvent.ACTION_DOWN) {
                        fingerDown = true;
                        v.setPressed(true);
                        v.setAlpha(0.72f);
                        if (auto) {
                            // Auto: behaves like a normal key. Press-and-hold
                            // keeps the key held; a quick tap sends a click.
                            clickLoopActive = false;
                            stopPulseSequence();
                            releaseHold();
                            if (hasControlKeys(item) && !autoKeyDown) {
                                autoKeyDown = true;
                                pressItemKeys();
                            }
                        } else if (click && hold) {
                            // Combined Clicking + Hold: tap toggles continuous
                            // clicking on/off until tapped again.
                            if (clickLoopActive) {
                                clickLoopActive = false;
                                stopPulseSequence();
                            } else {
                                clickLoopActive = true;
                                startPulse(doubleClick, true, true);
                            }
                        } else if (click) {
                            // Clicking: repeat while the button is held.
                            clickLoopActive = false;
                            startPulse(doubleClick, true, false);
                        } else if (hold) {
                            // Hold: tap toggles the key down/up.
                            stopPulseSequence();
                            toggleHold();
                        } else {
                            // Single (default) or Double click: one pulse per tap.
                            clickLoopActive = false;
                            releaseHold();
                            startPulse(doubleClick, false, false);
                        }
                        return true;
                    }
                    if (action == MotionEvent.ACTION_UP) {
                        fingerDown = false;
                        v.setPressed(false);
                        if (auto) {
                            releaseAuto();
                        }
                        updateControlView((TextView) v, item);
                        if (click && !hold) {
                            // Stop repeating, but let the current key pulse
                            // finish so a quick tap still registers reliably.
                            clickLoopActive = false;
                        }
                        return true;
                    }
                    if (action == MotionEvent.ACTION_CANCEL) {
                        fingerDown = false;
                        clickLoopActive = false;
                        v.setPressed(false);
                        updateControlView((TextView) v, item);
                        stopPulseSequence();
                        releaseHold();
                        releaseAuto();
                        return true;
                    }
                    return true;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = v.getX();
                        startY = v.getY();
                        moved = false;
                        v.setPressed(true);
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!moved && Math.hypot(dx, dy) > touchSlop) {
                            moved = true;
                        }
                        if (moved) {
                            float maxX = Math.max(0f,
                                    controlOverlayLayer.getWidth() - controlWidthPx(item));
                            float maxY = Math.max(0f,
                                    controlOverlayLayer.getHeight() - controlHeightPx(item));
                            float nx = Math.max(0f, Math.min(maxX, startX + dx));
                            float ny = Math.max(0f, Math.min(maxY, startY + dy));
                            v.setX(nx);
                            v.setY(ny);
                            item.x = maxX > 0f ? nx / maxX : 0f;
                            item.y = maxY > 0f ? ny / maxY : 0f;
                            syncConfigPositionFromItem(item);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        v.setPressed(false);
                        updateControlView((TextView) v, item);
                        if (!moved) {
                            showControlConfigDialog(item, (TextView) v);
                        } else {
                            syncConfigPositionFromItem(item);
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        v.setPressed(false);
                        updateControlView((TextView) v, item);
                        return true;
                    default:
                        return false;
                }
            }
        };
    }

    private boolean handleJoystickTouch(View v, MotionEvent event, ControlItem item,
            Set<Integer> activeKeys) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            activeKeys.clear();
            v.setPressed(true);
            v.setAlpha(0.72f);
            updateJoystickDirection(v, item, event, activeKeys);
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            updateJoystickDirection(v, item, event, activeKeys);
            return true;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            releaseJoystickKeys(activeKeys);
            v.setPressed(false);
            updateControlView((TextView) v, item);
            return true;
        }
        return false;
    }

    private void updateJoystickDirection(View v, ControlItem item, MotionEvent event,
            Set<Integer> activeKeys) {
        float radius = Math.max(1f, Math.min(v.getWidth(), v.getHeight()) * 0.5f);
        float nx = (event.getX() - v.getWidth() * 0.5f) / radius;
        float ny = (event.getY() - v.getHeight() * 0.5f) / radius;
        float magnitude = (float) Math.hypot(nx, ny);
        if (magnitude > 1f) {
            nx /= magnitude;
            ny /= magnitude;
        }
        if (v.getBackground() instanceof ControlShapeDrawable) {
            ((ControlShapeDrawable) v.getBackground())
                    .setJoystickBallOffset(nx, ny);
        }
        float threshold = 0.22f;
        boolean up = ny < -threshold;
        boolean down = ny > threshold;
        boolean left = nx < -threshold;
        boolean right = nx > threshold;
        updateJoystickKey(activeKeys, KeyEvent.KEYCODE_W, up);
        updateJoystickKey(activeKeys, KeyEvent.KEYCODE_S, down);
        updateJoystickKey(activeKeys, KeyEvent.KEYCODE_A, left);
        updateJoystickKey(activeKeys, KeyEvent.KEYCODE_D, right);
    }

    private void updateJoystickKey(Set<Integer> activeKeys, int keyCode, boolean pressed) {
        boolean active = activeKeys.contains(keyCode);
        if (pressed && !active) {
            activeKeys.add(keyCode);
            setControlKeyHeld(keyCode, true);
        } else if (!pressed && active) {
            activeKeys.remove(keyCode);
            setControlKeyHeld(keyCode, false);
        }
    }

    private void releaseJoystickKeys(Set<Integer> activeKeys) {
        if (activeKeys.isEmpty()) {
            return;
        }
        ArrayList<Integer> keys = new ArrayList<>(activeKeys);
        activeKeys.clear();
        for (Integer keyCode : keys) {
            setControlKeyHeld(keyCode, false);
        }
    }

    private void setControlKeyHeld(int keyCode, boolean held) {
        if (keyCode == 0) {
            return;
        }
        Integer count = controlHeldKeyCounts.get(keyCode);
        int current = count == null ? 0 : count;
        if (held) {
            controlHeldKeyCounts.put(keyCode, current + 1);
            if (current == 0) {
                sendControlKey(keyCode, KeyEvent.ACTION_DOWN);
            }
            return;
        }
        if (current <= 1) {
            controlHeldKeyCounts.remove(keyCode);
            if (current == 1) {
                sendControlKey(keyCode, KeyEvent.ACTION_UP);
            }
        } else {
            controlHeldKeyCounts.put(keyCode, current - 1);
        }
    }

    private void releaseAllControlKeys() {
        controlPulseGeneration++;
        controlClickHandler.removeCallbacksAndMessages(null);
        if (controlHeldKeyCounts.isEmpty()) {
            return;
        }
        ArrayList<Integer> keys = new ArrayList<>(controlHeldKeyCounts.keySet());
        controlHeldKeyCounts.clear();
        for (Integer keyCode : keys) {
            sendControlKey(keyCode, KeyEvent.ACTION_UP);
        }
    }

    private void sendControlKey(int keyCode, int action) {
        if (keyCode == 0) {
            return;
        }
        if (keyCode < 0) {
            sendControlMouseInput(keyCode, action);
            return;
        }
        long now = SystemClock.uptimeMillis();
        // Dispatch a full keyboard KeyEvent through the normal Activity key path.
        // MainActivity.dispatchKeyEvent forwards to nativeKeyHandler first and then
        // falls back to GameActivity's input dispatch, which is what hardware
        // keyboard events use. Calling nativeKeyHandler directly skips the
        // GameActivity path when nativeKeyHandler returns false, so on-screen
        // buttons and the joystick never reached gameplay.
        KeyEvent event = new KeyEvent(now, now, action, keyCode, 0, 0, -1, 0, 0,
                InputDevice.SOURCE_KEYBOARD);
        try {
            dispatchKeyEvent(event);
        } catch (Throwable error) {
            Log.w(TAG, "Failed to dispatch control key " + keyCode, error);
        }
    }

    private static int controlMouseButtonFlag(int keyCode) {
        switch (keyCode) {
            case CONTROL_MOUSE_LEFT:
                return MotionEvent.BUTTON_PRIMARY;
            case CONTROL_MOUSE_RIGHT:
                return MotionEvent.BUTTON_SECONDARY;
            case CONTROL_MOUSE_MIDDLE:
                return MotionEvent.BUTTON_TERTIARY;
            case CONTROL_MOUSE_BACK:
                return MotionEvent.BUTTON_BACK;
            case CONTROL_MOUSE_FORWARD:
                return MotionEvent.BUTTON_FORWARD;
            default:
                return 0;
        }
    }

    private void sendControlMouseInput(int keyCode, int action) {
        boolean down = action == KeyEvent.ACTION_DOWN;
        if (keyCode == CONTROL_MOUSE_SCROLL_UP
                || keyCode == CONTROL_MOUSE_SCROLL_DOWN) {
            if (down) {
                sendControlMouseScroll(
                        keyCode == CONTROL_MOUSE_SCROLL_UP ? 1f : -1f);
            }
            return;
        }
        int button = controlMouseButtonFlag(keyCode);
        if (button == 0) {
            return;
        }
        ensureSyntheticMousePosition();
        if (down) {
            sendSyntheticMouseButtonDown(button, syntheticMouseX, syntheticMouseY);
        } else {
            sendSyntheticMouseButtonUp(button, syntheticMouseX, syntheticMouseY);
        }
    }

    private static volatile Method motionEventSetActionButton;
    private static volatile boolean motionEventSetActionButtonResolved;

    private static boolean applyMotionEventActionButton(MotionEvent event,
            int button) {
        if (!motionEventSetActionButtonResolved) {
            synchronized (GameHostActivity.class) {
                if (!motionEventSetActionButtonResolved) {
                    try {
                        Method method = MotionEvent.class.getMethod(
                                "setActionButton", int.class);
                        method.setAccessible(true);
                        motionEventSetActionButton = method;
                    } catch (Throwable ignored) {
                    }
                    motionEventSetActionButtonResolved = true;
                }
            }
        }
        Method method = motionEventSetActionButton;
        if (method != null) {
            try {
                method.invoke(event, button);
                return true;
            } catch (Throwable error) {
                Log.w(TAG, "Unable to set mouse action button", error);
            }
        }
        return false;
    }

    private boolean isGameplayPointerLocked() {
        if (nativeCursorLocked) {
            return true;
        }
        try {
            View decor = getWindow() != null ? getWindow().getDecorView() : null;
            return decor != null && decor.hasPointerCapture();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean isHudScreenActive() {
        try {
            String screen = MC_GetActiveScreen();
            if (screen == null) {
                return false;
            }
            String name = screen.trim().toLowerCase(Locale.ROOT);
            if (name.isEmpty()) {
                return false;
            }
            return name.equals("hud")
                    || name.equals("hud_screen")
                    || name.equals("hudscreen")
                    || name.startsWith("hud_screen")
                    || name.startsWith("hudscreen")
                    || name.endsWith("hud_screen");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean isGameplayInputMode() {
        return isGameplayPointerLocked() || isHudScreenActive();
    }

    private void sendControlMouseScroll(float vertical) {
        if (isGameplayInputMode()) {
            dispatchSyntheticMouseEvent(MotionEvent.ACTION_SCROLL,
                    0f, 0f, syntheticMouseButtonsDown, 0, vertical, 0f, 0f, 0L,
                    InputDevice.SOURCE_MOUSE_RELATIVE);
            return;
        }
        ensureSyntheticMousePosition();
        dispatchSyntheticMouseEvent(MotionEvent.ACTION_SCROLL,
                syntheticMouseX, syntheticMouseY, syntheticMouseButtonsDown,
                0, vertical, 0f, 0f, 0L, InputDevice.SOURCE_MOUSE);
    }

    private void ensureSyntheticMousePosition() {
        if (!Float.isNaN(syntheticMouseX) && !Float.isNaN(syntheticMouseY)) {
            return;
        }
        int width = getResources().getDisplayMetrics().widthPixels;
        int height = getResources().getDisplayMetrics().heightPixels;
        View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (decor != null && decor.getWidth() > 0 && decor.getHeight() > 0) {
            width = decor.getWidth();
            height = decor.getHeight();
        }
        syntheticMouseX = width / 2f;
        syntheticMouseY = height / 2f;
    }

    private MotionEvent obtainMouseEventAt(long downTime, int motionAction,
            float x, float y, int buttonState, float verticalScroll,
            float relativeX, float relativeY, int source) {
        long now = SystemClock.uptimeMillis();
        if (downTime <= 0L) {
            downTime = now;
        }
        MotionEvent.PointerProperties[] properties =
                new MotionEvent.PointerProperties[1];
        properties[0] = new MotionEvent.PointerProperties();
        properties[0].id = 0;
        properties[0].toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[1];
        coords[0] = new MotionEvent.PointerCoords();
        coords[0].x = x;
        coords[0].y = y;
        coords[0].pressure = buttonState != 0
                || motionAction == MotionEvent.ACTION_DOWN
                || motionAction == MotionEvent.ACTION_BUTTON_PRESS ? 1f : 0f;
        coords[0].size = 1f;
        boolean relativeSource = source == InputDevice.SOURCE_MOUSE_RELATIVE;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            float axisRelativeX = relativeSource ? x : relativeX;
            float axisRelativeY = relativeSource ? y : relativeY;
            if (axisRelativeX != 0f) {
                coords[0].setAxisValue(
                        MotionEvent.AXIS_RELATIVE_X, axisRelativeX);
            }
            if (axisRelativeY != 0f) {
                coords[0].setAxisValue(
                        MotionEvent.AXIS_RELATIVE_Y, axisRelativeY);
            }
        }
        if (verticalScroll != 0f) {
            coords[0].setAxisValue(MotionEvent.AXIS_VSCROLL, verticalScroll);
        }
        return MotionEvent.obtain(downTime, now, motionAction, 1, properties,
                coords, 0, buttonState, 1f, 1f, 0, 0, source, 0);
    }

    private void dispatchSyntheticMouseEvent(int motionAction, float x, float y,
            int buttonState, int actionButton, float verticalScroll,
            float relativeX, float relativeY, long downTime, int source) {
        if (!runtimeStarted || failed) {
            return;
        }
        MotionEvent event = obtainMouseEventAt(downTime, motionAction, x, y,
                buttonState, verticalScroll, relativeX, relativeY, source);
        if (actionButton != 0 && (motionAction == MotionEvent.ACTION_BUTTON_PRESS
                || motionAction == MotionEvent.ACTION_BUTTON_RELEASE)) {
            applyMotionEventActionButton(event, actionButton);
        }
        try {
            processMotionEvent(event);
        } catch (Throwable error) {
            Log.w(TAG, "Failed to dispatch synthetic mouse event", error);
        } finally {
            event.recycle();
        }
    }

    private void dispatchSyntheticMouseHover(float x, float y,
            float relativeX, float relativeY) {
        syntheticMouseX = x;
        syntheticMouseY = y;
        dispatchSyntheticMouseEvent(MotionEvent.ACTION_HOVER_MOVE, x, y, 0, 0,
                0f, relativeX, relativeY, 0L, InputDevice.SOURCE_MOUSE);
    }

    private void sendSyntheticMouseButtonDown(int button, float x, float y) {
        sendSyntheticMouseButtonDown(button, x, y, isGameplayInputMode());
    }

    private void sendSyntheticMouseButtonDown(int button, float x, float y,
            boolean relative) {
        if (!runtimeStarted || failed) {
            return;
        }
        if (!relative) {
            syntheticMouseX = x;
            syntheticMouseY = y;
        }
        int count = syntheticMouseButtonCounts.getOrDefault(button, 0);
        syntheticMouseButtonCounts.put(button, count + 1);
        if (count > 0) {
            return;
        }
        int previousButtons = syntheticMouseButtonsDown;
        int nextButtons = previousButtons | button;
        if (previousButtons == 0) {
            syntheticMouseGestureDownTime = SystemClock.uptimeMillis();
            syntheticMouseGestureRelative = relative;
        }
        boolean gestureRelative = syntheticMouseGestureRelative;
        int source = gestureRelative
                ? InputDevice.SOURCE_MOUSE_RELATIVE
                : InputDevice.SOURCE_MOUSE;
        float eventX = gestureRelative ? 0f : x;
        float eventY = gestureRelative ? 0f : y;
        if (previousButtons == 0) {
            if (!gestureRelative) {
                dispatchSyntheticMouseHover(x, y, 0f, 0f);
            }
            syntheticMouseButtonsDown = nextButtons;
            dispatchSyntheticMouseEvent(MotionEvent.ACTION_DOWN,
                    eventX, eventY, nextButtons, 0, 0f, 0f, 0f,
                    syntheticMouseGestureDownTime, source);
        } else {
            syntheticMouseButtonsDown = nextButtons;
            dispatchSyntheticMouseEvent(MotionEvent.ACTION_MOVE,
                    eventX, eventY, nextButtons, 0, 0f, 0f, 0f,
                    syntheticMouseGestureDownTime, source);
        }
        dispatchSyntheticMouseEvent(MotionEvent.ACTION_BUTTON_PRESS,
                eventX, eventY, nextButtons, button, 0f, 0f, 0f,
                syntheticMouseGestureDownTime, source);
    }

    private void sendSyntheticMouseButtonMove(float x, float y,
            float dx, float dy) {
        if (!runtimeStarted || failed) {
            return;
        }
        if (syntheticMouseButtonsDown != 0 && syntheticMouseGestureRelative) {
            sendSyntheticRelativeMouseMove(dx, dy);
            return;
        }
        syntheticMouseX = x;
        syntheticMouseY = y;
        if (syntheticMouseButtonsDown == 0) {
            dispatchSyntheticMouseEvent(MotionEvent.ACTION_HOVER_MOVE,
                    x, y, 0, 0, 0f, dx, dy, 0L, InputDevice.SOURCE_MOUSE);
            return;
        }
        dispatchSyntheticMouseEvent(MotionEvent.ACTION_MOVE,
                x, y, syntheticMouseButtonsDown, 0, 0f, dx, dy,
                syntheticMouseGestureDownTime, InputDevice.SOURCE_MOUSE);
    }

    private void sendSyntheticRelativeMouseMove(float dx, float dy) {
        if (!runtimeStarted || failed || (dx == 0f && dy == 0f)) {
            return;
        }
        int buttons = syntheticMouseButtonsDown;
        long downTime = buttons != 0 && syntheticMouseGestureDownTime > 0L
                ? syntheticMouseGestureDownTime
                : 0L;
        dispatchSyntheticMouseEvent(MotionEvent.ACTION_MOVE,
                dx, dy, buttons, 0, 0f, dx, dy, downTime,
                InputDevice.SOURCE_MOUSE_RELATIVE);
    }

    private void sendSyntheticMouseButtonUp(int button, float x, float y) {
        int count = syntheticMouseButtonCounts.getOrDefault(button, 0);
        if (count <= 0) {
            return;
        }
        if (count > 1) {
            syntheticMouseButtonCounts.put(button, count - 1);
            return;
        }
        syntheticMouseButtonCounts.remove(button);
        int previousButtons = syntheticMouseButtonsDown;
        if ((previousButtons & button) == 0) {
            return;
        }
        boolean relative = syntheticMouseGestureRelative;
        if (!relative) {
            syntheticMouseX = x;
            syntheticMouseY = y;
        }
        int source = relative
                ? InputDevice.SOURCE_MOUSE_RELATIVE
                : InputDevice.SOURCE_MOUSE;
        float eventX = relative ? 0f : x;
        float eventY = relative ? 0f : y;
        int remaining = previousButtons & ~button;
        long downTime = syntheticMouseGestureDownTime > 0L
                ? syntheticMouseGestureDownTime
                : SystemClock.uptimeMillis();
        dispatchSyntheticMouseEvent(MotionEvent.ACTION_BUTTON_RELEASE,
                eventX, eventY, remaining, button, 0f, 0f, 0f,
                downTime, source);
        syntheticMouseButtonsDown = remaining;
        if (remaining == 0) {
            dispatchSyntheticMouseEvent(MotionEvent.ACTION_UP,
                    eventX, eventY, 0, 0, 0f, 0f, 0f, downTime, source);
            syntheticMouseGestureDownTime = 0L;
            syntheticMouseGestureRelative = false;
        } else {
            dispatchSyntheticMouseEvent(MotionEvent.ACTION_MOVE,
                    eventX, eventY, remaining, 0, 0f, 0f, 0f,
                    downTime, source);
        }
    }

    private void forceKeyboardMouseInputMode() {
        if (!runtimeStarted || failed || isGameplayPointerLocked()) {
            return;
        }
        nudgeMouseInputMode();
    }

    private static boolean isTouchInputEvent(MotionEvent event) {
        if (event == null) {
            return false;
        }
        int source = event.getSource();
        if ((source & InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
            return false;
        }
        int toolType = event.getToolType(0);
        if (toolType == MotionEvent.TOOL_TYPE_MOUSE) {
            return false;
        }
        if ((source & InputDevice.SOURCE_TOUCHSCREEN) == InputDevice.SOURCE_TOUCHSCREEN
                || (source & InputDevice.SOURCE_STYLUS) == InputDevice.SOURCE_STYLUS) {
            return true;
        }
        return toolType == MotionEvent.TOOL_TYPE_FINGER
                || toolType == MotionEvent.TOOL_TYPE_STYLUS;
    }

    @Override
    protected boolean processMotionEvent(MotionEvent event) {
        // Bedrock switches back to touch controls whenever it receives a raw
        // touch event. Keep touch input inside the launcher overlay and feed
        // converted mouse events to the game instead.
        if (isTouchInputEvent(event)) {
            return true;
        }
        return super.processMotionEvent(event);
    }

    private void cancelSyntheticTouchHold() {
        syntheticTouchHandler.removeCallbacks(syntheticTouchHoldRunnable);
        syntheticTouchHoldArmed = false;
    }

    private void triggerSyntheticTouchHold() {
        if (syntheticTouchPointerId < 0 || !syntheticTouchGameplay
                || syntheticTouchMoved || syntheticTouchHoldTriggered
                || syntheticTouchHotbar) {
            return;
        }
        int button = screenTapMouseButton();
        if (button == 0) {
            return;
        }
        syntheticTouchHoldArmed = false;
        syntheticTouchHoldTriggered = true;
        syntheticTouchPrimaryDown = true;
        syntheticTouchActiveButton = button;
        sendSyntheticMouseButtonDown(button, 0f, 0f, true);
    }

    private void releaseSyntheticTouchMouse() {
        cancelSyntheticTouchHold();
        if (syntheticTouchPrimaryDown) {
            int button = syntheticTouchActiveButton != 0
                    ? syntheticTouchActiveButton : MotionEvent.BUTTON_PRIMARY;
            sendSyntheticMouseButtonUp(button,
                    syntheticTouchLastX, syntheticTouchLastY);
            syntheticTouchPrimaryDown = false;
        }
        syntheticTouchActiveButton = 0;
        syntheticTouchHotbar = false;
        syntheticTouchHoldTriggered = false;
        syntheticTouchPointerId = -1;
        syntheticTouchMoved = false;
        syntheticTouchGameplay = false;
        syntheticTouchAccumX = 0f;
        syntheticTouchAccumY = 0f;
        syntheticTouchLookRemainderX = 0f;
        syntheticTouchLookRemainderY = 0f;
    }

    private void queueSyntheticLookMove(float dx, float dy) {
        syntheticTouchLookRemainderX += dx;
        syntheticTouchLookRemainderY += dy;
        int moveX = (int) syntheticTouchLookRemainderX;
        int moveY = (int) syntheticTouchLookRemainderY;
        if (moveX == 0 && moveY == 0) {
            return;
        }
        syntheticTouchLookRemainderX -= moveX;
        syntheticTouchLookRemainderY -= moveY;
        sendSyntheticRelativeMouseMove(moveX, moveY);
    }

    private void beginGameMouseTouch(MotionEvent event, int index) {
        releaseSyntheticTouchMouse();
        syntheticTouchPointerId = event.getPointerId(index);
        float x = event.getX(index);
        float y = event.getY(index);
        syntheticTouchDownX = x;
        syntheticTouchDownY = y;
        syntheticTouchLastX = x;
        syntheticTouchLastY = y;
        syntheticTouchAccumX = 0f;
        syntheticTouchAccumY = 0f;
        syntheticTouchMoved = false;
        syntheticTouchHoldTriggered = false;
        syntheticTouchGameplay = isGameplayInputMode();
        syntheticTouchHotbar = syntheticTouchGameplay && isHotbarTouch(x, y);
        if (syntheticTouchHotbar) {
            // The Minecraft hotbar sits at the bottom of the HUD and expects
            // touch input to select slots. Do not turn it into camera look or
            // an attack; a touch tap is injected when the finger lifts.
            syntheticTouchActiveButton = 0;
            syntheticTouchPrimaryDown = false;
        } else if (syntheticTouchGameplay) {
            // Do not press on touch down. A drag is camera look; only an
            // intentional long hold presses the configured tap button.
            if (screenTapAction != SCREEN_TAP_NONE) {
                syntheticTouchHoldArmed = true;
                syntheticTouchHandler.postDelayed(syntheticTouchHoldRunnable,
                        GAMEPLAY_TOUCH_HOLD_MS);
            }
        } else {
            // Inventory/menu: press immediately so items can be dragged.
            syntheticTouchPrimaryDown = true;
            syntheticTouchActiveButton = MotionEvent.BUTTON_PRIMARY;
            sendSyntheticMouseButtonDown(MotionEvent.BUTTON_PRIMARY, x, y, false);
        }
    }

    private void sendHotbarSlotKey(float x) {
        if (!runtimeStarted || failed) {
            return;
        }
        int width = controlOverlayLayer != null && controlOverlayLayer.getWidth() > 0
                ? controlOverlayLayer.getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        int height = controlOverlayLayer != null && controlOverlayLayer.getHeight() > 0
                ? controlOverlayLayer.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        if (width <= 0 || height <= 0) {
            return;
        }
        float hotbarWidth = Math.min(width * 0.5f, height * 0.68f);
        float left = (width - hotbarWidth) / 2f;
        float right = left + hotbarWidth;
        int slot = (int) Math.floor((x - left) / Math.max(1f, right - left) * 9f) + 1;
        slot = Math.max(1, Math.min(9, slot));
        int keyCode = KeyEvent.KEYCODE_1 + (slot - 1);
        sendControlKey(keyCode, KeyEvent.ACTION_DOWN);
        sendControlKey(keyCode, KeyEvent.ACTION_UP);
    }

    private void nudgeMouseInputMode() {
        if (!runtimeStarted || failed) {
            return;
        }
        int width = getResources().getDisplayMetrics().widthPixels;
        int height = getResources().getDisplayMetrics().heightPixels;
        View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (decor != null && decor.getWidth() > 0 && decor.getHeight() > 0) {
            width = decor.getWidth();
            height = decor.getHeight();
        }
        float x = width / 2f;
        float y = height / 2f;
        dispatchSyntheticMouseHover(x, y, 0f, 0f);
        dispatchSyntheticMouseHover(x + 1f, y, 1f, 0f);
        dispatchSyntheticMouseHover(x, y, -1f, 0f);
    }

    private boolean isHotbarTouch(float x, float y) {
        int width = controlOverlayLayer != null && controlOverlayLayer.getWidth() > 0
                ? controlOverlayLayer.getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        int height = controlOverlayLayer != null && controlOverlayLayer.getHeight() > 0
                ? controlOverlayLayer.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        if (width <= 0 || height <= 0) {
            return false;
        }
        float hotbarWidth = Math.min(width * 0.5f, height * 0.68f);
        float left = (width - hotbarWidth) / 2f;
        float right = left + hotbarWidth;
        float top = height * 0.83f;
        return x >= left && x <= right && y >= top && y <= height;
    }

    private void finishGameMouseTouch(MotionEvent event, boolean cancelled,
            boolean allowTap) {
        cancelSyntheticTouchHold();
        if (!syntheticTouchGameplay) {
            int index = event.findPointerIndex(syntheticTouchPointerId);
            if (index >= 0) {
                syntheticTouchLastX = event.getX(index);
                syntheticTouchLastY = event.getY(index);
            }
            releaseSyntheticTouchMouse();
            return;
        }
        if (syntheticTouchHotbar) {
            int index = event.findPointerIndex(syntheticTouchPointerId);
            if (index >= 0) {
                syntheticTouchLastX = event.getX(index);
                syntheticTouchLastY = event.getY(index);
            }
            if (!cancelled && allowTap && !syntheticTouchMoved) {
                sendHotbarSlotKey(syntheticTouchLastX);
            }
            releaseSyntheticTouchMouse();
            return;
        }
        if (!cancelled && allowTap && !syntheticTouchMoved
                && !syntheticTouchHoldTriggered) {
            // Short tap/click: emit the configured mouse click.
            int button = screenTapMouseButton();
            if (button != 0) {
                syntheticTouchActiveButton = button;
                sendSyntheticMouseButtonDown(button, 0f, 0f, true);
                sendSyntheticMouseButtonUp(button, 0f, 0f);
            }
            syntheticTouchPrimaryDown = false;
        }
        releaseSyntheticTouchMouse();
    }

    private boolean handleGameMouseTouch(MotionEvent event) {
        if (!runtimeStarted || failed) {
            return true;
        }
        if (modeMenuOpen) {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                setModeMenuOpen(false);
            }
            releaseSyntheticTouchMouse();
            return true;
        }
        if (controlEditorActive || hudEditorActive) {
            releaseSyntheticTouchMouse();
            return true;
        }
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (syntheticTouchPointerId < 0) {
                    beginGameMouseTouch(event, event.getActionIndex());
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                int index = syntheticTouchPointerId < 0 ? -1
                        : event.findPointerIndex(syntheticTouchPointerId);
                if (index < 0) {
                    return true;
                }
                float x = event.getX(index);
                float y = event.getY(index);
                float dx = x - syntheticTouchLastX;
                float dy = y - syntheticTouchLastY;
                syntheticTouchLastX = x;
                syntheticTouchLastY = y;
                if (syntheticTouchHotbar) {
                    if (Math.hypot(x - syntheticTouchDownX,
                            y - syntheticTouchDownY) > ViewConfiguration.get(this)
                            .getScaledTouchSlop()) {
                        syntheticTouchMoved = true;
                    }
                } else if (syntheticTouchGameplay) {
                    syntheticTouchAccumX += dx;
                    syntheticTouchAccumY += dy;
                    if (!syntheticTouchMoved) {
                        float slop = ViewConfiguration.get(this).getScaledTouchSlop();
                        if (Math.hypot(syntheticTouchAccumX, syntheticTouchAccumY)
                                <= slop) {
                            return true;
                        }
                        syntheticTouchMoved = true;
                        cancelSyntheticTouchHold();
                        float moveX = syntheticTouchAccumX;
                        float moveY = syntheticTouchAccumY;
                        syntheticTouchAccumX = 0f;
                        syntheticTouchAccumY = 0f;
                        queueSyntheticLookMove(moveX, moveY);
                    } else {
                        queueSyntheticLookMove(dx, dy);
                    }
                } else {
                    sendSyntheticMouseButtonMove(x, y, dx, dy);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                if (syntheticTouchPointerId < 0) {
                    return true;
                }
                int actionIndex = event.getActionIndex();
                int liftedId = event.getPointerId(actionIndex);
                if (syntheticTouchPointerId != liftedId) {
                    return true;
                }
                if (action == MotionEvent.ACTION_POINTER_UP
                        && event.getPointerCount() > 1) {
                    int nextIndex = -1;
                    for (int i = 0; i < event.getPointerCount(); i++) {
                        if (event.getPointerId(i) != liftedId) {
                            nextIndex = i;
                            break;
                        }
                    }
                    finishGameMouseTouch(event, true, false);
                    if (nextIndex >= 0) {
                        beginGameMouseTouch(event, nextIndex);
                    }
                    return true;
                }
                finishGameMouseTouch(event, false, true);
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                finishGameMouseTouch(event, true, false);
                return true;
            }
            default:
                return true;
        }
    }

    private void showControlConfigDialog(ControlItem item, TextView view) {
        openControlConfigPage(item);
    }

    private void closeControlConfigPage() {
        closeConfigKeyPage();
        removeConfigPageFromOverlay(controlConfigPage);
        controlConfigPage = null;
        configKeyPage = null;
        configControlItem = null;
        configNameInput = null;
        configNamePreview = null;
        hideSoftKeyboard();
        configKeyButton = null;
        configXSlider = null;
        configYSlider = null;
        configBgColorButton = null;
        configTextColorButton = null;
        configBorderColorButton = null;
        configKeyChips.clear();
        configKeyChipCodes.clear();
        configBorderChips.clear();
        configModeToggles.clear();
        updatingConfigControls = false;
        closeActiveModeDialog();
    }

    private void removeControlItem(ControlItem item) {
        if (item == null || activeControlPreset == null) {
            return;
        }
        String label = plainControlLabel(item.label,
                "joystick".equals(item.type) ? "Joystick" : "Button");
        activeControlPreset.items.remove(item);
        closeControlConfigPage();
        renderControlOverlay();
        saveControlPresets(false);
        showToast("Removed " + label);
    }

    private static String keyControlLabel(int keyCode) {
        for (ControlKeyDef[] row : CONTROL_KEY_ROWS) {
            for (ControlKeyDef def : row) {
                if (def.keyCode == keyCode) {
                    return def.label;
                }
            }
        }
        return "Key " + keyCode;
    }

    private static void syncLegacyControlKey(ControlItem item) {
        if (item == null) {
            return;
        }
        if (item.keys.isEmpty()) {
            item.keyName = "Unassigned";
            item.keyCode = 0;
        } else {
            ControlKeyBinding first = item.keys.get(0);
            item.keyName = first.label;
            item.keyCode = first.keyCode;
        }
    }

    private static void ensureKeyBindings(ControlItem item) {
        if (item == null || !item.keys.isEmpty() || item.keyCode == 0) {
            return;
        }
        String label = item.keyName == null || item.keyName.trim().isEmpty()
                ? keyControlLabel(item.keyCode) : item.keyName;
        item.keys.add(new ControlKeyBinding(label, item.keyCode, 0));
        syncLegacyControlKey(item);
    }

    private static boolean hasControlKeys(ControlItem item) {
        if (item == null) {
            return false;
        }
        ensureKeyBindings(item);
        for (ControlKeyBinding binding : item.keys) {
            if (binding != null && binding.keyCode != 0) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasControlKeyCode(ControlItem item, int keyCode) {
        if (item == null || keyCode == 0) {
            return false;
        }
        ensureKeyBindings(item);
        for (ControlKeyBinding binding : item.keys) {
            if (binding != null && binding.keyCode == keyCode) {
                return true;
            }
        }
        return false;
    }

    private static String controlKeySummary(ControlItem item) {
        if (item == null) {
            return "Unassigned";
        }
        ensureKeyBindings(item);
        if (item.keys.isEmpty()) {
            return "Unassigned";
        }
        StringBuilder builder = new StringBuilder();
        for (ControlKeyBinding binding : item.keys) {
            if (binding == null || binding.keyCode == 0) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(" + ");
            }
            builder.append(binding.label);
        }
        return builder.length() == 0 ? "Unassigned" : builder.toString();
    }

    private String configKeyButtonLabel(ControlItem item) {
        return "Select Keys: " + controlKeySummary(item);
    }

    private void updateConfigKeyButton() {
        if (configKeyButton != null && configControlItem != null) {
            configKeyButton.setText(configKeyButtonLabel(configControlItem));
        }
    }

    private void promptControlKeyDelay(ControlKeyBinding binding, Runnable onChanged) {
        if (binding == null) {
            return;
        }
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        styleConfigInput(input);
        input.setText(String.valueOf(Math.max(0, binding.delayMs)));
        input.setSelection(input.getText().length());
        TextView hint = new TextView(this);
        hint.setText("Delay in milliseconds after pressing the button. 0 = instant.");
        hint.setTextColor(0xFF8B93A1);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(6);
        container.addView(hint, hintParams);
        showModeDialog("Delay: " + binding.label, container, "Save", dismiss -> {
            String raw = input.getText() == null ? ""
                    : input.getText().toString().trim();
            int value;
            try {
                value = raw.isEmpty() ? 0 : Integer.parseInt(raw);
            } catch (NumberFormatException error) {
                showToast("Enter a delay in milliseconds");
                return;
            }
            if (value < 0 || value > 10000) {
                showToast("Delay must be 0-10000 ms");
                return;
            }
            binding.delayMs = value;
            dismiss.run();
            if (onChanged != null) {
                onChanged.run();
            }
        });
        input.requestFocus();
    }

    private void addControlNameSection(LinearLayout content, ControlItem item,
            TextView title, boolean joystickItem) {
        content.addView(configSectionLabel("Name"), configSectionLabelParams(dp(2)));
        EditText input = new EditText(this);
        input.setHint("Enter name or SVG, e.g. Jump <svg>...</svg>");
        input.setText(item.label == null ? "" : item.label);
        input.setSingleLine(false);
        input.setMaxLines(4);
        input.setHorizontallyScrolling(false);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        styleConfigInput(input);
        input.setSelection(input.getText() == null ? 0 : input.getText().length());
        configNameInput = input;
        final String fallbackType = joystickItem ? "Joystick" : "Button";
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count,
                    int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before,
                    int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                item.label = s == null ? "" : s.toString();
                refreshControlItemViews(item);
                if (title != null) {
                    title.setText(plainControlLabel(item.label, fallbackType)
                            + " Config");
                }
            }
        });
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        inputParams.topMargin = dp(6);
        content.addView(input, inputParams);

        configNamePreview = new TextView(this);
        configNamePreview.setGravity(Gravity.CENTER);
        configNamePreview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        configNamePreview.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        configNamePreview.setIncludeFontPadding(false);
        configNamePreview.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                joystickItem ? dp(92) : ViewGroup.LayoutParams.MATCH_PARENT,
                joystickItem ? dp(92) : ViewGroup.LayoutParams.WRAP_CONTENT);
        if (joystickItem) {
            previewParams.gravity = Gravity.CENTER_HORIZONTAL;
        }
        previewParams.topMargin = dp(8);
        content.addView(configNamePreview, previewParams);
        updateConfigNamePreview(item);

        TextView nameHint = new TextView(this);
        nameHint.setText("The control shows only this text. You can mix text and "
                + "SVG in any order, or paste raw <svg>...</svg> markup.");
        nameHint.setTextColor(0xFF8B93A1);
        nameHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(4);
        content.addView(nameHint, hintParams);

        addControlSvgPicker(content, input, item);
    }

    private void addControlSvgPicker(LinearLayout content, EditText input,
            ControlItem item) {
        ArrayList<String> names = getBuiltInControlSvgNames();
        if (names.isEmpty()) {
            return;
        }
        content.addView(configSectionLabel("SVG Icons"),
                configSectionLabelParams(dp(16)));
        HorizontalScrollView iconScroll = new HorizontalScrollView(this);
        iconScroll.setHorizontalScrollBarEnabled(false);
        iconScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout iconRow = new LinearLayout(this);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        iconRow.setGravity(Gravity.CENTER_VERTICAL);
        int iconTint = 0xFFF2F4F7;
        int added = 0;
        for (String name : names) {
            String markup = getBuiltInControlSvgMarkup(name);
            SvgVector vector = getSvgVector(markup);
            if (vector == null) {
                continue;
            }
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setClickable(true);
            cell.setFocusable(true);
            cell.setPadding(dp(4), dp(4), dp(4), dp(4));
            cell.setBackground(pressableBackground(
                    overlayElementFill(overlayButtonStyle, 0xFF242A32), dp(9),
                    overlayElementBorder(overlayButtonStyle), dp(1)));

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(new SvgDrawable(vector, iconTint));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(
                    dp(28), dp(28));
            iconParams.gravity = Gravity.CENTER_HORIZONTAL;
            cell.addView(icon, iconParams);

            TextView iconLabel = new TextView(this);
            iconLabel.setText(name);
            iconLabel.setTextColor(0xFFB0B7C3);
            iconLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            iconLabel.setGravity(Gravity.CENTER);
            iconLabel.setSingleLine(true);
            cell.addView(iconLabel, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            cell.setOnClickListener(v -> insertSvgTokenInNameInput(input,
                    "[svg:" + name + "]"));
            LinearLayout.LayoutParams cellParams = new LinearLayout.LayoutParams(
                    dp(58), dp(60));
            if (added > 0) {
                cellParams.leftMargin = dp(6);
            }
            iconRow.addView(cell, cellParams);
            added++;
        }
        if (added == 0) {
            return;
        }
        iconScroll.addView(iconRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollParams.topMargin = dp(6);
        content.addView(iconScroll, scrollParams);

        TextView svgHint = new TextView(this);
        svgHint.setText("Tap an icon to insert it at the cursor. Selected icon tokens "
                + "look like [svg:name].");
        svgHint.setTextColor(0xFF8B93A1);
        svgHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout.LayoutParams svgHintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        svgHintParams.topMargin = dp(4);
        content.addView(svgHint, svgHintParams);
    }

    private void insertSvgTokenInNameInput(EditText input, String token) {
        if (input == null || token == null) {
            return;
        }
        Editable editable = input.getText();
        if (editable == null) {
            input.setText(token);
            input.setSelection(token.length());
            return;
        }
        int start = input.getSelectionStart();
        int end = input.getSelectionEnd();
        if (start < 0 || start > editable.length()) {
            start = editable.length();
        }
        if (end < 0 || end > editable.length()) {
            end = editable.length();
        }
        if (start > end) {
            int temp = start;
            start = end;
            end = temp;
        }
        editable.replace(start, end, token);
        input.setSelection(Math.min(editable.length(), start + token.length()));
    }

    private void closeConfigKeyPage() {
        removeConfigPageFromOverlay(configKeyPage);
        configKeyPage = null;
        configKeyChips.clear();
        configKeyChipCodes.clear();
        if (controlConfigPage != null) {
            controlConfigPage.setVisibility(View.VISIBLE);
            bringConfigPageToFront(controlConfigPage);
            if (controlEditorTopBar != null) {
                controlEditorTopBar.bringToFront();
            }
        }
    }

    private void openConfigKeyPage(ControlItem item, FrameLayout page) {
        if (item == null || page == null) {
            return;
        }
        closeConfigKeyPage();
        ensureKeyBindings(item);
        FrameLayout keyPage = new FrameLayout(this);
        SidebarBackdropDrawable keyBackground = modeCardDrawable(dp(18));
        keyPage.setBackground(keyBackground);
        bindModeBackdrop(keyPage, keyBackground, false);
        keyPage.setClickable(true);
        keyPage.setFocusable(true);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16), dp(14), dp(16), dp(12));
        keyPage.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("Select Keys");
        title.setTextColor(0xFFF2F4F7);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setSingleLine(true);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView backButton = menuActionButton("Back", v -> closeConfigKeyPage());
        LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        backParams.leftMargin = dp(8);
        header.addView(backButton, backParams);
        column.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout selectedSection = new LinearLayout(this);
        selectedSection.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams selectedSectionParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        selectedSectionParams.topMargin = dp(10);
        column.addView(selectedSection, selectedSectionParams);

        TextView selectedTitle = new TextView(this);
        selectedTitle.setText("Selected keys (tap a key to set delay)");
        selectedTitle.setTextColor(0xFFB0B7C3);
        selectedTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        selectedTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        selectedSection.addView(selectedTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView selectedScroll = new HorizontalScrollView(this);
        selectedScroll.setHorizontalScrollBarEnabled(false);
        selectedScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout selectedRow = new LinearLayout(this);
        selectedRow.setOrientation(LinearLayout.HORIZONTAL);
        selectedRow.setGravity(Gravity.CENTER_VERTICAL);
        selectedScroll.addView(selectedRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams selectedScrollParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        selectedScrollParams.topMargin = dp(6);
        selectedSection.addView(selectedScroll, selectedScrollParams);

        final Runnable[] rebuildSelected = new Runnable[1];
        rebuildSelected[0] = () -> {
            selectedRow.removeAllViews();
            if (item.keys.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText("No keys selected");
                empty.setTextColor(0xFF8B93A1);
                empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                empty.setGravity(Gravity.CENTER_VERTICAL);
                empty.setPadding(dp(2), 0, dp(2), 0);
                selectedRow.addView(empty, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
                return;
            }
            int selectedFill = overlayButtonStyle == OVERLAY_STYLE_TRANSPARENT
                    ? accentColor(0x66) : (overlayAccent | 0xFF000000);
            int selectedBorder = accentColor(0xCC);
            int added = 0;
            for (ControlKeyBinding binding : item.keys) {
                if (binding == null || binding.keyCode == 0) {
                    continue;
                }
                LinearLayout pill = new LinearLayout(this);
                pill.setOrientation(LinearLayout.HORIZONTAL);
                pill.setGravity(Gravity.CENTER_VERTICAL);
                pill.setPadding(dp(10), 0, dp(5), 0);
                pill.setClickable(true);
                pill.setFocusable(true);
                pill.setBackground(pressableBackground(
                        selectedFill, dp(9), selectedBorder, dp(1)));

                TextView keyLabel = new TextView(this);
                keyLabel.setText(binding.label);
                keyLabel.setTextColor(0xFFFFFFFF);
                keyLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                keyLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                keyLabel.setSingleLine(true);
                pill.addView(keyLabel, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView delayLabel = new TextView(this);
                delayLabel.setText(binding.delayMs + " ms");
                delayLabel.setTextColor(0xFFE0E6F0);
                delayLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                delayLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                delayLabel.setSingleLine(true);
                delayLabel.setPadding(dp(6), dp(2), dp(6), dp(2));
                delayLabel.setBackground(pressableBackground(
                        accentColor(0x33), dp(6), accentColor(0x88), dp(1)));
                LinearLayout.LayoutParams delayParams =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                delayParams.leftMargin = dp(8);
                pill.addView(delayLabel, delayParams);

                pill.setOnClickListener(v -> promptControlKeyDelay(binding, () -> {
                    rebuildSelected[0].run();
                    updateConfigKeyButton();
                }));
                LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
                if (added > 0) {
                    pillParams.leftMargin = dp(6);
                }
                selectedRow.addView(pill, pillParams);
                added++;
            }
        };
        rebuildSelected[0].run();

        ScrollView keyScroll = new ScrollView(this);
        keyScroll.setFillViewport(true);
        keyScroll.setVerticalScrollBarEnabled(false);
        keyScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout keyContent = new LinearLayout(this);
        keyContent.setOrientation(LinearLayout.VERTICAL);
        keyContent.setPadding(0, 0, 0, dp(18));
        keyScroll.addView(keyContent, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams keyScrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        keyScrollParams.topMargin = dp(10);
        column.addView(keyScroll, keyScrollParams);

        keyContent.addView(configSectionLabel("Keyboard"), configSectionLabelParams(0));
        HorizontalScrollView selectedKeyRowScroll = null;
        TextView selectedKeyChip = null;
        boolean mouseSectionAdded = false;
        int rowTopMarginPx = dp(6);
        for (int r = 0; r < CONTROL_KEY_ROWS.length; r++) {
            ControlKeyDef[] keyDefs = CONTROL_KEY_ROWS[r];
            if (keyDefs.length > 0 && keyDefs[0].keyCode < 0 && !mouseSectionAdded) {
                mouseSectionAdded = true;
                keyContent.addView(configSectionLabel("Mouse"),
                        configSectionLabelParams(dp(16)));
                rowTopMarginPx = dp(6);
            }
            HorizontalScrollView keyRowScroll = new HorizontalScrollView(this);
            keyRowScroll.setHorizontalScrollBarEnabled(false);
            keyRowScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            LinearLayout keyRow = new LinearLayout(this);
            keyRow.setOrientation(LinearLayout.HORIZONTAL);
            keyRow.setGravity(Gravity.CENTER_VERTICAL);
            for (int i = 0; i < keyDefs.length; i++) {
                final ControlKeyDef keyDef = keyDefs[i];
                TextView chip = createConfigChip(keyDef.label);
                chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                chip.setOnClickListener(v -> {
                    configControlItem = item;
                    int existingIndex = -1;
                    for (int k = 0; k < item.keys.size(); k++) {
                        ControlKeyBinding candidate = item.keys.get(k);
                        if (candidate != null
                                && candidate.keyCode == keyDef.keyCode) {
                            existingIndex = k;
                            break;
                        }
                    }
                    if (existingIndex >= 0) {
                        item.keys.remove(existingIndex);
                    } else {
                        item.keys.add(new ControlKeyBinding(
                                keyDef.label, keyDef.keyCode, 0));
                    }
                    syncLegacyControlKey(item);
                    updateConfigKeyChips();
                    rebuildSelected[0].run();
                    refreshControlItemViews(item);
                    updateConfigKeyButton();
                });
                configKeyChips.add(chip);
                configKeyChipCodes.add(keyDef.keyCode);
                if (selectedKeyChip == null
                        && hasControlKeyCode(item, keyDef.keyCode)) {
                    selectedKeyChip = chip;
                    selectedKeyRowScroll = keyRowScroll;
                }
                LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
                if (i > 0) {
                    chipParams.leftMargin = dp(5);
                }
                keyRow.addView(chip, chipParams);
            }
            keyRowScroll.addView(keyRow, new HorizontalScrollView.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams keyRowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            keyRowParams.topMargin = rowTopMarginPx;
            rowTopMarginPx = dp(4);
            keyContent.addView(keyRowScroll, keyRowParams);
        }

        updateConfigKeyChips();
        configKeyPage = keyPage;
        if (controlConfigPage != null) {
            controlConfigPage.setVisibility(View.INVISIBLE);
        }
        addCenteredConfigPage(keyPage, column, keyScroll, this::closeConfigKeyPage);
        if (controlEditorTopBar != null) {
            controlEditorTopBar.bringToFront();
        }
        if (selectedKeyChip != null) {
            final ScrollView scrollTo = keyScroll;
            final HorizontalScrollView rowScrollTo = selectedKeyRowScroll;
            final TextView chipTo = selectedKeyChip;
            keyPage.post(() -> {
                if (rowScrollTo != null) {
                    rowScrollTo.smoothScrollTo(
                            Math.max(0, chipTo.getLeft() - dp(8)), 0);
                }
                Rect rect = new Rect();
                chipTo.getDrawingRect(rect);
                scrollTo.offsetDescendantRectToMyCoords(chipTo, rect);
                scrollTo.smoothScrollTo(0, Math.max(0, rect.top - dp(8)));
            });
        }
    }

    private void openControlConfigPage(ControlItem item) {
        if (modeMenuOverlay == null || item == null || !controlEditorActive) {
            return;
        }
        closeControlConfigPage();
        configControlItem = item;

        FrameLayout page = new FrameLayout(this);
        SidebarBackdropDrawable pageBackground = modeCardDrawable(dp(18));
        page.setBackground(pageBackground);
        bindModeBackdrop(page, pageBackground, false);
        page.setClickable(true);
        page.setFocusable(true);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16), dp(14), dp(16), dp(12));
        page.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        boolean joystickItem = "joystick".equals(item.type);
        String controlLabel = plainControlLabel(item.label,
                joystickItem ? "Joystick" : "Button");
        title.setText(controlLabel + " Config");
        title.setTextColor(0xFFF2F4F7);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setSingleLine(true);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView doneButton = menuActionButton("Done", v -> closeControlConfigPage());
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        doneParams.leftMargin = dp(8);
        header.addView(doneButton, doneParams);
        column.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(18));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        column.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        addControlNameSection(content, item, title, joystickItem);

        if (!joystickItem) {
        configKeyButton = menuActionButton(configKeyButtonLabel(item),
                v -> openConfigKeyPage(item, page));
        content.addView(configKeyButton, configButtonParams(0));

        content.addView(configSectionLabel("Action"), configSectionLabelParams(dp(16)));
        String[] modeLabels = {"Single", "Hold", "Clicking", "Auto (hold / click)",
                "Double click"};
        int[] modeBits = {
                CONTROL_ACTION_SINGLE, CONTROL_ACTION_HOLD,
                CONTROL_ACTION_CLICK, CONTROL_ACTION_AUTO, CONTROL_ACTION_DOUBLE
        };
        final int actionAccent = overlayAccent | 0xFF000000;
        for (int i = 0; i < modeLabels.length; i++) {
            final int bit = modeBits[i];
            LinearLayout actionRow = new LinearLayout(this);
            actionRow.setOrientation(LinearLayout.HORIZONTAL);
            actionRow.setGravity(Gravity.CENTER_VERTICAL);
            actionRow.setPadding(dp(12), 0, dp(8), 0);
            actionRow.setClickable(true);
            actionRow.setFocusable(true);
            actionRow.setBackground(pressableBackground(
                    overlayElementFill(overlayToggleStyle, 0xFF242A32), dp(10),
                    overlayElementBorder(overlayToggleStyle), dp(1)));

            TextView modeLabel = new TextView(this);
            modeLabel.setText(modeLabels[i]);
            modeLabel.setTextColor(0xFFF2F4F7);
            modeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            modeLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            modeLabel.setSingleLine(true);
            modeLabel.setGravity(Gravity.CENTER_VERTICAL);
            actionRow.addView(modeLabel, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Switch toggle = new Switch(this);
            toggle.setShowText(false);
            toggle.setChecked(false);
            toggle.setClickable(false);
            toggle.setFocusable(false);
            applyToggleSwitchTheme(toggle);
            actionRow.addView(toggle, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            actionRow.setOnClickListener(v -> {
                configControlItem = item;
                int current = normalizeControlActionModes(item.actionModes);
                if (bit == CONTROL_ACTION_SINGLE) {
                    item.actionModes = CONTROL_ACTION_SINGLE;
                } else if (bit == CONTROL_ACTION_AUTO) {
                    item.actionModes = (current & CONTROL_ACTION_AUTO) != 0
                            ? CONTROL_ACTION_SINGLE : CONTROL_ACTION_AUTO;
                } else if ((current & bit) != 0) {
                    item.actionModes = normalizeControlActionModes(current & ~bit);
                } else {
                    item.actionModes = (current
                            & ~CONTROL_ACTION_SINGLE & ~CONTROL_ACTION_AUTO) | bit;
                }
                updateConfigModeToggles();
            });
            configModeToggles.add(toggle);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            rowParams.topMargin = i == 0 ? dp(6) : dp(4);
            content.addView(actionRow, rowParams);
        }
        TextView actionHint = new TextView(this);
        actionHint.setText("Single: one press per click. Hold: tap to hold/unhold. "
                + "Clicking: repeats while held. Auto: hold holds, tap clicks. "
                + "Clicking + Hold: tap to toggle repeat.");
        actionHint.setTextColor(0xFF8B93A1);
        actionHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout.LayoutParams actionHintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        actionHintParams.topMargin = dp(4);
        content.addView(actionHint, actionHintParams);

        LinearLayout durationRow = new LinearLayout(this);
        durationRow.setOrientation(LinearLayout.HORIZONTAL);
        durationRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView durationLabel = new TextView(this);
        durationLabel.setText("Click duration (ms)");
        durationLabel.setTextColor(0xFFF2F4F7);
        durationLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        durationLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        durationRow.addView(durationLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        EditText durationInput = new EditText(this);
        durationInput.setSingleLine(true);
        durationInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        styleConfigInput(durationInput);
        durationInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        durationInput.setGravity(Gravity.CENTER);
        durationInput.setSelectAllOnFocus(true);
        durationInput.setPadding(dp(6), 0, dp(6), dp(6));
        int initialDuration = Math.max(10, Math.min(5000, item.clickDurationMs));
        durationInput.setText(String.valueOf(initialDuration));
        durationInput.setSelection(durationInput.getText().length());
        durationInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                Integer parsed = parsePositiveInt(s == null ? "" : s.toString());
                if (parsed != null && parsed >= 10 && parsed <= 5000) {
                    item.clickDurationMs = parsed;
                }
            }
        });
        durationInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                return;
            }
            Integer parsed = parsePositiveInt(
                    durationInput.getText() == null ? ""
                            : durationInput.getText().toString());
            if (parsed != null) {
                item.clickDurationMs = Math.max(10, Math.min(5000, parsed));
            }
            durationInput.setText(String.valueOf(item.clickDurationMs));
            durationInput.setSelection(durationInput.getText().length());
        });
        LinearLayout.LayoutParams durationInputParams = new LinearLayout.LayoutParams(
                dp(120), dp(42));
        durationInputParams.leftMargin = dp(10);
        durationRow.addView(durationInput, durationInputParams);
        LinearLayout.LayoutParams durationRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        durationRowParams.topMargin = dp(10);
        content.addView(durationRow, durationRowParams);
        } else {
            TextView joystickInfo = new TextView(this);
            joystickInfo.setText("Joystick movement uses W/A/S/D.");
            joystickInfo.setTextColor(0xFFB0B7C3);
            joystickInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            content.addView(joystickInfo, configButtonParams(0));
        }

        content.addView(configSectionLabel("Colours"), configSectionLabelParams(dp(16)));
        LinearLayout colorRow = new LinearLayout(this);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        configBgColorButton = menuActionButton(
                colorButtonLabel("Background", item.backgroundColor),
                v -> showControlColorDialog("Background Colour", item.backgroundColor,
                        color -> {
                            item.backgroundColor = color;
                            configBgColorButton.setText(
                                    colorButtonLabel("Background", color));
                            refreshControlItemViews(item);
                        }));
        configTextColorButton = menuActionButton(
                colorButtonLabel("Text", item.textColor),
                v -> showControlColorDialog("Text Colour", item.textColor,
                        color -> {
                            item.textColor = color;
                            configTextColorButton.setText(
                                    colorButtonLabel("Text", color));
                            refreshControlItemViews(item);
                        }));
        configBorderColorButton = menuActionButton(
                colorButtonLabel("Border", item.borderColor),
                v -> showControlColorDialog("Border Colour", item.borderColor,
                        color -> {
                            item.borderColor = color;
                            configBorderColorButton.setText(
                                    colorButtonLabel("Border", color));
                            refreshControlItemViews(item);
                        }));
        TextView[] colorButtons = {
                configBgColorButton, configTextColorButton, configBorderColorButton
        };
        for (int i = 0; i < colorButtons.length; i++) {
            TextView colorButton = colorButtons[i];
            colorButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            colorButton.setPadding(dp(4), 0, dp(4), 0);
            LinearLayout.LayoutParams colorParams = new LinearLayout.LayoutParams(
                    0, dp(42), 1f);
            if (i > 0) {
                colorParams.leftMargin = dp(6);
            }
            colorRow.addView(colorButton, colorParams);
        }
        content.addView(colorRow, configButtonParams(dp(8)));

        if (joystickItem) {
            ConfigSliderRow radiusRow = buildConfigSliderRow(
                    "Joystick radius", 0, 60, Math.round(item.cornerRadius), " dp",
                    value -> {
                        item.cornerRadius = value;
                        refreshControlItemViews(item);
                    });
            ConfigSliderRow ballRadiusRow = buildConfigSliderRow(
                    "Ball radius", 0, 60, Math.round(item.ballRadius), " dp",
                    value -> {
                        item.ballRadius = value;
                        refreshControlItemViews(item);
                    });
            content.addView(configSliderPair(radiusRow, ballRadiusRow),
                    configSliderParams());
        } else {
            ConfigSliderRow radiusRow = buildConfigSliderRow(
                    "Border radius", 0, 60, Math.round(item.cornerRadius), " dp",
                    value -> {
                        item.cornerRadius = value;
                        refreshControlItemViews(item);
                    });
            content.addView(radiusRow.view, configSliderParams());
        }

        content.addView(configSectionLabel("Effects"), configSectionLabelParams(dp(16)));
        ConfigSliderRow blurRow = buildConfigSliderRow(
                "Blur", 0, 40, Math.round(clampRange(item.blur, 0f, 40f)), " px",
                value -> {
                    item.blur = value;
                    refreshControlItemViews(item);
                });
        ConfigSliderRow opacityRow = buildConfigSliderRow(
                "Opacity", 0, 100,
                Math.round(clampRange(item.opacity, 0f, 100f)), "%",
                value -> {
                    item.opacity = value;
                    refreshControlItemViews(item);
                });
        content.addView(configSliderPair(blurRow, opacityRow),
                configSliderParams());

        content.addView(configSectionLabel("Border sides"), configSectionLabelParams(dp(16)));
        HorizontalScrollView borderScroll = new HorizontalScrollView(this);
        borderScroll.setHorizontalScrollBarEnabled(false);
        borderScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout borderRow = new LinearLayout(this);
        borderRow.setOrientation(LinearLayout.HORIZONTAL);
        borderRow.setGravity(Gravity.CENTER_VERTICAL);
        String[] borderLabels = {"All", "Top", "Right", "Bottom", "Left"};
        int[] borderValues = {
                CONTROL_BORDER_ALL, CONTROL_BORDER_TOP, CONTROL_BORDER_RIGHT,
                CONTROL_BORDER_BOTTOM, CONTROL_BORDER_LEFT
        };
        for (int i = 0; i < borderLabels.length; i++) {
            final int index = i;
            TextView chip = createConfigChip(borderLabels[i]);
            chip.setOnClickListener(v -> {
                configControlItem = item;
                if (index == 0) {
                    item.borderSides = (item.borderSides & CONTROL_BORDER_ALL)
                            == CONTROL_BORDER_ALL ? 0 : CONTROL_BORDER_ALL;
                } else {
                    item.borderSides = (item.borderSides & CONTROL_BORDER_ALL)
                            ^ borderValues[index];
                }
                updateConfigBorderChips();
                refreshControlItemViews(item);
            });
            configBorderChips.add(chip);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            if (i > 0) {
                chipParams.leftMargin = dp(6);
            }
            borderRow.addView(chip, chipParams);
        }
        borderScroll.addView(borderRow, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams borderScrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        borderScrollParams.topMargin = dp(6);
        content.addView(borderScroll, borderScrollParams);

        content.addView(configSectionLabel("Size"), configSectionLabelParams(dp(16)));
        ConfigSliderRow widthRow = buildConfigSliderRow(
                joystickItem ? "Joystick W" : "Width", 40, 240,
                Math.round(item.width), " dp",
                value -> {
                    item.width = value;
                    refreshControlItemViews(item);
                });
        ConfigSliderRow heightRow = buildConfigSliderRow(
                joystickItem ? "Joystick H" : "Height", 32, 160,
                Math.round(item.height), " dp",
                value -> {
                    item.height = value;
                    refreshControlItemViews(item);
                });
        content.addView(configSliderPair(widthRow, heightRow), configSliderParams());
        if (joystickItem) {
            ConfigSliderRow ballWidthRow = buildConfigSliderRow(
                    "Ball W", 12, 120,
                    Math.round(clampRange(item.ballWidth, 12f, 120f)), " dp",
                    value -> {
                        item.ballWidth = value;
                        refreshControlItemViews(item);
                    });
            ConfigSliderRow ballHeightRow = buildConfigSliderRow(
                    "Ball H", 12, 120,
                    Math.round(clampRange(item.ballHeight, 12f, 120f)), " dp",
                    value -> {
                        item.ballHeight = value;
                        refreshControlItemViews(item);
                    });
            content.addView(configSliderPair(ballWidthRow, ballHeightRow),
                    configSliderParams());
        }

        content.addView(configSectionLabel("Position"), configSectionLabelParams(dp(16)));
        configXSlider = buildConfigSliderRow(
                "X", 0, 100, Math.round(clamp01(item.x) * 100f), "%",
                value -> {
                    item.x = value / 100f;
                    updateControlPosition(item);
                });
        configYSlider = buildConfigSliderRow(
                "Y", 0, 100, Math.round(clamp01(item.y) * 100f), "%",
                value -> {
                    item.y = value / 100f;
                    updateControlPosition(item);
                });
        content.addView(configSliderPair(configXSlider, configYSlider),
                configSliderParams());
        TextView positionHint = new TextView(this);
        positionHint.setText("You can also drag the control directly while in the editor");
        positionHint.setTextColor(0xFF8B93A1);
        positionHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout.LayoutParams positionHintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        positionHintParams.topMargin = dp(6);
        content.addView(positionHint, positionHintParams);

        addControlVisibilitySection(content, item);

        content.addView(configSectionLabel("Manage"),
                configSectionLabelParams(dp(16)));
        if (!joystickItem) {
            TextView cloneButton = menuActionButton("Clone Button",
                    v -> cloneControlItem(item));
            content.addView(cloneButton, configButtonParams(dp(6)));
        }
        TextView removeButton = dangerActionButton("Remove Control",
                v -> removeControlItem(item));
        content.addView(removeButton, configButtonParams(dp(6)));

        updateConfigKeyChips();
        updateConfigModeToggles();
        updateConfigBorderChips();
        controlConfigPage = page;
        addCenteredConfigPage(page, column, scroll, this::closeControlConfigPage);
        if (controlEditorTopBar != null) {
            controlEditorTopBar.bringToFront();
        }
    }

    private void addCenteredConfigPage(FrameLayout page, LinearLayout column,
            ScrollView scroll, Runnable onOutsideDismiss) {
        if (modeMenuOverlay == null || page == null) {
            return;
        }
        int rootWidth = modeMenuOverlay.getWidth() > 0
                ? modeMenuOverlay.getWidth()
                : getResources().getDisplayMetrics().widthPixels;
        int rootHeight = modeMenuOverlay.getHeight() > 0
                ? modeMenuOverlay.getHeight()
                : getResources().getDisplayMetrics().heightPixels;
        int width = Math.min(dp(CONFIG_PAGE_MAX_WIDTH_DP),
                Math.max(dp(200), Math.round(rootWidth * 0.75f)));
        final int maxHeight = Math.min(dp(CONFIG_PAGE_MAX_HEIGHT_DP),
                Math.max(dp(200), Math.round(rootHeight * 0.80f)));

        FrameLayout container = new FrameLayout(this);
        container.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackgroundColor(0x00000000);
        scrim.setClickable(true);
        scrim.setFocusable(true);
        if (onOutsideDismiss != null) {
            scrim.setOnClickListener(v -> onOutsideDismiss.run());
        }
        container.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                width, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        container.addView(page, lp);
        modeMenuOverlay.addView(container, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        container.bringToFront();
        page.post(() -> {
            if (page.getParent() == null) {
                return;
            }
            if (page.getHeight() > maxHeight) {
                FrameLayout.LayoutParams params =
                        (FrameLayout.LayoutParams) page.getLayoutParams();
                params.height = maxHeight;
                page.setLayoutParams(params);
                if (column != null) {
                    column.setLayoutParams(new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                }
                if (scroll != null
                        && scroll.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                    LinearLayout.LayoutParams scrollParams =
                            (LinearLayout.LayoutParams) scroll.getLayoutParams();
                    scrollParams.height = 0;
                    scrollParams.weight = 1f;
                    scroll.setLayoutParams(scrollParams);
                }
            }
        });
    }

    private LinearLayout.LayoutParams configSectionLabelParams(int topMarginPx) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = topMarginPx;
        return params;
    }

    private TextView configSectionLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(0xFFB0B7C3);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return label;
    }

    private LinearLayout.LayoutParams configButtonParams(int topMarginPx) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        params.topMargin = topMarginPx;
        return params;
    }

    private LinearLayout.LayoutParams configSliderParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(12);
        return params;
    }

    private LinearLayout configSliderPair(ConfigSliderRow left,
            ConfigSliderRow right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftParams.rightMargin = dp(8);
        row.addView(left.view, leftParams);
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rightParams.leftMargin = dp(8);
        row.addView(right.view, rightParams);
        return row;
    }

    private String colorButtonLabel(String label, int color) {
        return label + ": " + formatControlColor(color);
    }

    private static String formatControlColor(int color) {
        return String.format(Locale.US, "#%08X", color);
    }

    private static Integer parsePositiveInt(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private static Integer parseControlColor(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        if (text.length() == 3) {
            StringBuilder expanded = new StringBuilder(6);
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                expanded.append(c).append(c);
            }
            text = expanded.toString();
        }
        if (text.length() == 6) {
            text = "FF" + text;
        }
        if (text.length() != 8) {
            return null;
        }
        try {
            return (int) Long.parseLong(text, 16);
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private TextView createConfigChip(String label) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextColor(0xFFB0B7C3);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        chip.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        chip.setGravity(Gravity.CENTER);
        chip.setSingleLine(true);
        chip.setPadding(dp(12), 0, dp(12), 0);
        chip.setClickable(true);
        chip.setFocusable(true);
        chip.setBackground(pressableBackground(
                overlayElementFill(overlayButtonStyle, 0xFF242A32), dp(9),
                overlayElementBorder(overlayButtonStyle), dp(1)));
        return chip;
    }

    private void styleConfigChip(TextView chip, boolean selected) {
        if (chip == null) {
            return;
        }
        int selectedFill = overlayButtonStyle == OVERLAY_STYLE_TRANSPARENT
                ? accentColor(0x66) : (overlayAccent | 0xFF000000);
        int unselectedFill = overlayElementFill(overlayButtonStyle, 0xFF242A32);
        chip.setTextColor(selected ? 0xFFFFFFFF : 0xFFD0D5DD);
        chip.setBackground(pressableBackground(
                selected ? selectedFill : unselectedFill,
                dp(9),
                selected ? accentColor(0xCC) : overlayElementBorder(overlayButtonStyle),
                dp(1)));
    }

    private Switch addConfigToggleRow(LinearLayout content, String label, boolean checked,
            int topMarginPx, ControlToggleCallback callback) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(8), 0);
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackground(pressableBackground(
                overlayElementFill(overlayToggleStyle, 0xFF242A32), dp(10),
                overlayElementBorder(overlayToggleStyle), dp(1)));

        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextColor(0xFFF2F4F7);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        labelView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        labelView.setSingleLine(true);
        labelView.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(labelView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Switch toggle = new Switch(this);
        toggle.setShowText(false);
        toggle.setClickable(false);
        toggle.setFocusable(false);
        applyToggleSwitchTheme(toggle);
        toggle.setChecked(checked);
        row.addView(toggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> {
            boolean next = !toggle.isChecked();
            boolean accepted = callback.onToggle(next);
            toggle.setChecked(accepted);
        });
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        rowParams.topMargin = topMarginPx;
        content.addView(row, rowParams);
        return toggle;
    }

    private void addControlVisibilitySection(LinearLayout content, ControlItem item) {
        content.addView(configSectionLabel("Visibility"), configSectionLabelParams(dp(16)));
        addConfigToggleRow(content, "In-game", item.showInGame, dp(6), next -> {
            if (!next && !item.showOutGame) {
                showToast("Select at least one visibility mode");
                return item.showInGame;
            }
            item.showInGame = next;
            refreshControlItemViews(item);
            return next;
        });
        addConfigToggleRow(content, "Out-game", item.showOutGame, dp(4), next -> {
            if (!next && !item.showInGame) {
                showToast("Select at least one visibility mode");
                return item.showOutGame;
            }
            item.showOutGame = next;
            refreshControlItemViews(item);
            return next;
        });
        TextView hint = new TextView(this);
        hint.setText("In-game: visible only in world. Out-game: visible everywhere "
                + "except in world. Select both to always show this control.");
        hint.setTextColor(0xFF8B93A1);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(4);
        content.addView(hint, hintParams);
    }

    private void updateConfigKeyChips() {
        if (configControlItem == null) {
            return;
        }
        for (int i = 0; i < configKeyChips.size()
                && i < configKeyChipCodes.size(); i++) {
            styleConfigChip(configKeyChips.get(i),
                    hasControlKeyCode(configControlItem,
                            configKeyChipCodes.get(i)));
        }
    }

    private void updateConfigModeToggles() {
        if (configControlItem == null) {
            return;
        }
        int[] modeBits = {
                CONTROL_ACTION_SINGLE, CONTROL_ACTION_HOLD,
                CONTROL_ACTION_CLICK, CONTROL_ACTION_AUTO, CONTROL_ACTION_DOUBLE
        };
        int modes = normalizeControlActionModes(configControlItem.actionModes);
        for (int i = 0; i < configModeToggles.size() && i < modeBits.length; i++) {
            configModeToggles.get(i).setChecked((modes & modeBits[i]) != 0);
        }
    }

    private void updateConfigBorderChips() {
        if (configControlItem == null) {
            return;
        }
        int sides = configControlItem.borderSides & CONTROL_BORDER_ALL;
        int[] borderValues = {
                CONTROL_BORDER_ALL, CONTROL_BORDER_TOP, CONTROL_BORDER_RIGHT,
                CONTROL_BORDER_BOTTOM, CONTROL_BORDER_LEFT
        };
        for (int i = 0; i < configBorderChips.size()
                && i < borderValues.length; i++) {
            boolean selected = i == 0
                    ? sides == CONTROL_BORDER_ALL
                    : (sides & borderValues[i]) != 0;
            styleConfigChip(configBorderChips.get(i), selected);
        }
    }

    private ConfigSliderRow buildConfigSliderRow(String label, int min, int max,
            int value, String suffix, ControlProgressCallback callback) {
        ConfigSliderRow row = new ConfigSliderRow();
        row.min = min;
        row.suffix = suffix;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        row.view = box;

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(0xFFF2F4F7);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.valueView = new TextView(this);
        row.valueView.setTextColor(0xFFB0B7C3);
        row.valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        row.valueView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(name, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(row.valueView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        SeekBar seekBar = new SeekBar(this);
        applySliderTheme(seekBar);
        seekBar.setMax(Math.max(0, max - min));
        int clamped = Math.max(min, Math.min(max, value));
        seekBar.setProgress(clamped - min);
        row.seekBar = seekBar;
        row.valueView.setText(clamped + suffix);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int actual = min + progress;
                row.valueView.setText(actual + suffix);
                if (fromUser && !updatingConfigControls) {
                    callback.onValue(actual);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
        box.addView(seekBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void updateControlPosition(ControlItem item) {
        View actual = findControlView(item);
        if (actual != null) {
            positionControlView(actual, item);
        }
    }

    private void syncConfigPositionFromItem(ControlItem item) {
        if (configControlItem != item) {
            return;
        }
        if (configXSlider != null) {
            updatingConfigControls = true;
            configXSlider.setValueSilently(
                    Math.round(clamp01(item.x) * 100f));
            updatingConfigControls = false;
        }
        if (configYSlider != null) {
            updatingConfigControls = true;
            configYSlider.setValueSilently(
                    Math.round(clamp01(item.y) * 100f));
            updatingConfigControls = false;
        }
    }

    private void hideSoftKeyboard() {
        try {
            View focused = getCurrentFocus();
            if (focused != null) {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                                getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.hideSoftInputFromWindow(focused.getWindowToken(), 0);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void showControlColorDialog(String title, int currentColor,
            ControlColorCallback callback) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        EditText input = new EditText(this);
        input.setSingleLine(true);
        styleConfigInput(input);
        input.setHint("#AARRGGBB");
        input.setText(formatControlColor(currentColor));
        input.setSelection(input.getText().length());
        container.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        View preview = new View(this);
        preview.setBackground(roundedBackground(
                currentColor, dp(8), 0x66FFFFFF, dp(1)));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(30));
        previewParams.topMargin = dp(8);
        container.addView(preview, previewParams);

        final int[] palette = {
                0x00000000, 0xDD242A32, 0xFF15181D, 0xFF2D333B,
                0xFF6B7280, 0xFFB0B7C3, 0xFFFFFFFF, 0xFF000000,
                0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047,
                0xFF00ACC1, 0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA,
                0xFFD81B60, 0xFF795548, 0xFF00C853, 0xFF006400
        };
        LinearLayout paletteLayout = new LinearLayout(this);
        paletteLayout.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams paletteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        paletteParams.topMargin = dp(10);
        int columns = 5;
        for (int i = 0; i < palette.length; i += columns) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < columns; j++) {
                int index = i + j;
                if (index >= palette.length) {
                    View spacer = new View(this);
                    LinearLayout.LayoutParams spacerParams =
                            new LinearLayout.LayoutParams(0, dp(28), 1f);
                    addSwatchMargins(spacerParams);
                    row.addView(spacer, spacerParams);
                    continue;
                }
                final int color = palette[index];
                View swatch = new View(this);
                swatch.setBackground(roundedBackground(
                        color, dp(5), 0x66FFFFFF, dp(1)));
                swatch.setClickable(true);
                swatch.setFocusable(true);
                swatch.setOnClickListener(v -> {
                    input.setText(formatControlColor(color));
                    input.setSelection(input.getText().length());
                });
                LinearLayout.LayoutParams swatchParams =
                        new LinearLayout.LayoutParams(0, dp(28), 1f);
                addSwatchMargins(swatchParams);
                row.addView(swatch, swatchParams);
            }
            paletteLayout.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        container.addView(paletteLayout, paletteParams);

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                Integer parsed = parseControlColor(s == null ? "" : s.toString());
                if (parsed != null) {
                    preview.setBackground(roundedBackground(
                            parsed, dp(8), 0x66FFFFFF, dp(1)));
                }
            }
        });

        showModeDialog(title, container, "Apply", dismiss -> {
            Integer parsed = parseControlColor(
                    input.getText() == null ? "" : input.getText().toString());
            if (parsed == null) {
                showToast("Enter a colour like #RRGGBB or #AARRGGBB");
                return;
            }
            dismiss.run();
            callback.onColor(parsed);
        });
        input.requestFocus();
    }

    private void addSwatchMargins(LinearLayout.LayoutParams params) {
        params.leftMargin = dp(2);
        params.rightMargin = dp(2);
        params.topMargin = dp(2);
        params.bottomMargin = dp(2);
    }

    private static final class BottomBorderDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int borderHeightPx;

        BottomBorderDrawable(int color, int borderHeightPx) {
            this.borderHeightPx = borderHeightPx;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
        }

        void setBorderColor(int color) {
            paint.setColor(color);
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            canvas.drawRect(
                    bounds.left,
                    Math.max(bounds.top, bounds.bottom - borderHeightPx),
                    bounds.right,
                    bounds.bottom,
                    paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static final class MenuTabItem {
        final LinearLayout view;
        final TextView label;
        final BottomBorderDrawable border;

        MenuTabItem(LinearLayout view, TextView label, BottomBorderDrawable border) {
            this.view = view;
            this.label = label;
            this.border = border;
        }
    }

    private final ArrayList<MenuTabItem> leftMenuTabs = new ArrayList<>();
    private final ArrayList<MenuTabItem> rightMenuTabs = new ArrayList<>();

    private LinearLayout menuTabsRow(boolean left) {
        ArrayList<MenuTabItem> tabs = left ? leftMenuTabs : rightMenuTabs;
        tabs.clear();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        String[] labels = left
                ? new String[] {"Control", "HUD", "Theme"}
                : new String[] {"Tap-1", "Tap-2", "Tap-3", "Tap-4", "Tap-5"};
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            final String labelText = labels[i];
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(2), dp(10), dp(2), dp(10));
            tab.setClickable(true);
            tab.setFocusable(true);
            tab.setContentDescription(labelText);

            BottomBorderDrawable border = new BottomBorderDrawable(0xFF6B7280, dp(2));
            tab.setBackground(border);

            TextView label = new TextView(this);
            label.setText(labelText);
            label.setTextColor(0xFFB0B7C3);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            tab.addView(label, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            tabs.add(new MenuTabItem(tab, label, border));
            tab.setOnClickListener(v -> updateMenuTabSelection(left, index));

            LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            row.addView(tab, tabParams);
        }
        updateMenuTabSelection(left, 0);
        return row;
    }

    private void updateMenuTabSelection(boolean left, int selectedIndex) {
        ArrayList<MenuTabItem> tabs = left ? leftMenuTabs : rightMenuTabs;
        int accent = overlayAccent | 0xFF000000;
        for (int i = 0; i < tabs.size(); i++) {
            MenuTabItem item = tabs.get(i);
            boolean selected = i == selectedIndex;
            item.border.setBorderColor(selected ? accent : 0xFF6B7280);
            item.label.setTextColor(selected ? 0xFFFFFFFF : 0xFFB0B7C3);
        }
        if (left) {
            leftMenuTabIndex = selectedIndex;
            boolean showControl = selectedIndex == 0;
            boolean showHud = selectedIndex == 1;
            boolean showTheme = selectedIndex == 2;
            if (!showControl) {
                setControlDropdownOpen(false);
            }
            if (leftControlPanel != null) {
                leftControlPanel.setVisibility(showControl ? View.VISIBLE : View.GONE);
            }
            if (leftHudPanel != null) {
                leftHudPanel.setVisibility(showHud ? View.VISIBLE : View.GONE);
            }
            if (leftThemePanel != null) {
                leftThemePanel.setVisibility(showTheme ? View.VISIBLE : View.GONE);
            }
            if (leftFeaturePanel != null) {
                leftFeaturePanel.setVisibility(showTheme ? View.VISIBLE : View.GONE);
            }
        }
    }

    private LinearLayout menuToggleRow(String labelText) {
        int accent = overlayAccent | 0xFF000000;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(8), 0);
        row.setBackground(pressableBackground(
                overlayToggleRowFill(false), dp(10), 0, 0));
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(labelText);

        TextView label = new TextView(this);
        label.setText(labelText);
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
        applyToggleSwitchTheme(toggle);
        row.addView(toggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setTag(toggle);
        return row;
    }

    private File overlayThemePropertiesFile() {
        if (gameFilesDir == null) {
            return null;
        }
        return new File(new File(gameFilesDir, "ksmcl"), "theme.properties");
    }

    private static String overlayThemeHex(int color) {
        return String.format(Locale.US, "#%06X", color & 0x00FFFFFF);
    }

    private static int menuThemeIndexForColor(int color) {
        int rgb = color & 0x00FFFFFF;
        for (int i = 0; i < MENU_THEME_COLORS.length; i++) {
            if ((MENU_THEME_COLORS[i] & 0x00FFFFFF) == rgb) {
                return i;
            }
        }
        return 100;
    }

    private static String trimFloatSetting(float value) {
        if (Math.abs(value - Math.round(value)) < 0.001f) {
            return String.valueOf(Math.round(value));
        }
        return String.format(Locale.US, "%.2f", value);
    }

    private void saveOverlayThemeSettings() {
        File file = overlayThemePropertiesFile();
        if (file == null) {
            return;
        }
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            LinkedHashMap<String, String> values = new LinkedHashMap<>();
            if (file.isFile()) {
                try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String trimmed = line.trim();
                        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                            continue;
                        }
                        int eq = trimmed.indexOf('=');
                        if (eq <= 0) {
                            continue;
                        }
                        values.put(trimmed.substring(0, eq).trim(),
                                trimmed.substring(eq + 1).trim());
                    }
                }
            }
            String hex = overlayThemeHex(overlayAccent);
            values.put("menu_theme_color", hex);
            values.put("menu_theme_index",
                    String.valueOf(menuThemeIndexForColor(overlayAccent)));
            values.put("menu_custom_hex", hex);
            values.put("menu_blur", trimFloatSetting(overlayMenuBlur));
            values.put("menu_opacity", trimFloatSetting(overlayMenuOpacity));
            values.put("menu_card_blur", trimFloatSetting(overlayCardBlur));
            values.put("menu_card_opacity", trimFloatSetting(overlayCardOpacity));
            values.put("menu_surface_style", String.valueOf(overlayMenuSurfaceStyle));
            values.put("menu_button_style", String.valueOf(overlayButtonStyle));
            values.put("menu_dropdown_style", String.valueOf(overlayDropdownStyle));
            values.put("menu_toggle_style", String.valueOf(overlayToggleStyle));
            values.put("menu_slider_style", String.valueOf(overlaySliderStyle));
            values.put("menu_card_style", String.valueOf(overlayCardStyle));
            try (FileWriter writer = new FileWriter(file, false)) {
                for (Map.Entry<String, String> entry : values.entrySet()) {
                    writer.write(entry.getKey() + "=" + entry.getValue() + "\n");
                }
            }
        } catch (Throwable error) {
            Log.w(TAG, "Unable to save Mode Menu theme settings", error);
        }
    }

    private void addThemeLabel(LinearLayout parent, String text, float sizeSp,
            int color, boolean bold, int topMarginDp) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        view.setLineSpacing(0f, 1.08f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(Math.max(0, topMarginDp));
        parent.addView(view, params);
    }

    private void addThemeDivider(LinearLayout parent) {
        View divider = new View(this);
        divider.setBackgroundColor(0x22FFFFFF);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        params.topMargin = dp(14);
        params.bottomMargin = dp(2);
        parent.addView(divider, params);
    }

    private void updateThemeStyleGroup(ThemeStyleGroup group, int selectedStyle) {
        if (group == null) {
            return;
        }
        for (ThemeStyleChip chip : group.chips) {
            styleConfigChip(chip.view, chip.style == selectedStyle);
        }
    }

    private ThemeStyleGroup buildThemeStyleSelector(String labelText, int currentStyle,
            ControlProgressCallback callback) {
        ThemeStyleGroup group = new ThemeStyleGroup();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        group.view = box;

        TextView label = new TextView(this);
        label.setText(labelText);
        label.setTextColor(0xFFF2F4F7);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        box.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < OVERLAY_STYLE_LABELS.length; i++) {
            final int style = OVERLAY_STYLE_VALUES[i];
            TextView chip = createConfigChip(OVERLAY_STYLE_LABELS[i]);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            chip.setPadding(dp(2), 0, dp(2), 0);
            chip.setOnClickListener(v -> callback.onValue(style));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                    0, dp(34), 1f);
            if (i > 0) {
                chipParams.leftMargin = dp(5);
            }
            row.addView(chip, chipParams);
            group.chips.add(new ThemeStyleChip(style, chip));
        }
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(5);
        box.addView(row, rowParams);
        updateThemeStyleGroup(group, currentStyle);
        return group;
    }

    private void addThemeSelector(LinearLayout panel, ThemeStyleGroup group, int topDp) {
        if (panel == null || group == null || group.view == null) {
            return;
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(topDp);
        panel.addView(group.view, params);
    }

    private LinearLayout buildThemePanel() {
        themeColorSwatches.clear();
        themeColorValues.clear();
        themeCustomColorInput = null;
        themeApplyButton = null;

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.TOP);

        addThemeLabel(panel, "Theme", 18, 0xFFFFFFFF, true, 0);
        addThemeLabel(panel, "Customize the in-game Mode Menu overlay.",
                11, 0xFFB0B7C3, false, 2);

        addThemeLabel(panel, "Mode Menu Theme", 14, 0xFFFFFFFF, true, 14);
        addThemeLabel(panel, "Choose an accent color for the Mode Menu overlay.",
                11, 0xFFB0B7C3, false, 2);
        LinearLayout swatchRow = null;
        for (int i = 0; i < MENU_THEME_COLORS.length; i++) {
            if (i % 5 == 0) {
                swatchRow = new LinearLayout(this);
                swatchRow.setOrientation(LinearLayout.HORIZONTAL);
                swatchRow.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                rowParams.topMargin = dp(5);
                panel.addView(swatchRow, rowParams);
            }
            final int color = MENU_THEME_COLORS[i];
            View swatch = new View(this);
            swatch.setClickable(true);
            swatch.setFocusable(true);
            swatch.setContentDescription("Mode Menu theme color");
            LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(
                    dp(28), dp(28));
            swatchParams.rightMargin = dp(8);
            swatch.setOnClickListener(v -> applyOverlayAccent(color));
            swatchRow.addView(swatch, swatchParams);
            themeColorSwatches.add(swatch);
            themeColorValues.add(color);
        }

        addThemeLabel(panel, "Custom Color", 11, 0xFFB0B7C3, false, 10);
        LinearLayout customRow = new LinearLayout(this);
        customRow.setOrientation(LinearLayout.HORIZONTAL);
        customRow.setGravity(Gravity.CENTER_VERTICAL);

        EditText input = new EditText(this);
        input.setHint("#RRGGBB");
        input.setSingleLine(true);
        input.setText(overlayThemeHex(overlayAccent));
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        styleConfigInput(input);
        themeCustomColorInput = input;
        customRow.addView(input, new LinearLayout.LayoutParams(
                0, dp(42), 1f));

        TextView apply = menuActionButton("Apply", v -> applyThemeCustomColor());
        apply.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        apply.setPadding(dp(4), 0, dp(4), 0);
        themeApplyButton = apply;
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(
                dp(64), dp(42));
        applyParams.leftMargin = dp(6);
        customRow.addView(apply, applyParams);
        LinearLayout.LayoutParams customRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        customRowParams.topMargin = dp(4);
        panel.addView(customRow, customRowParams);

        addThemeDivider(panel);
        addThemeLabel(panel, "Mode Menu Surface", 14, 0xFFFFFFFF, true, 2);
        addThemeLabel(panel,
                "Transparent keeps the glass blur with no fill. Theme shade tints the surface with the selected Mode Menu theme colour.",
                11, 0xFFB0B7C3, false, 2);
        themeSurfaceGroup = buildThemeStyleSelector("Panel Fill",
                overlayMenuSurfaceStyle, value -> {
                    overlayMenuSurfaceStyle = clampOverlayStyle(value);
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(false);
                });
        addThemeSelector(panel, themeSurfaceGroup, 8);

        themeBlurSlider = buildConfigSliderRow("Menu Blur", 0, 40,
                Math.round(overlayMenuBlur), " px", value -> {
                    overlayMenuBlur = Math.max(0f, Math.min(40f, value));
                    saveOverlayThemeSettings();
                    scheduleThemeBackdropRefresh();
                });
        LinearLayout.LayoutParams blurParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        blurParams.topMargin = dp(10);
        panel.addView(themeBlurSlider.view, blurParams);

        themeOpacitySlider = buildConfigSliderRow("Menu Opacity", 0, 100,
                Math.round(overlayMenuOpacity), "%", value -> {
                    overlayMenuOpacity = Math.max(0f, Math.min(100f, value));
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(false);
                });
        LinearLayout.LayoutParams opacityParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        opacityParams.topMargin = dp(8);
        panel.addView(themeOpacitySlider.view, opacityParams);

        addThemeDivider(panel);
        addThemeLabel(panel, "Control Elements", 14, 0xFFFFFFFF, true, 2);
        addThemeLabel(panel,
                "Choose completely transparent, dark, or a shade of the Mode Menu theme colour for each control type.",
                11, 0xFFB0B7C3, false, 2);

        themeButtonGroup = buildThemeStyleSelector("Buttons", overlayButtonStyle,
                value -> {
                    overlayButtonStyle = clampOverlayStyle(value);
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(true);
                });
        addThemeSelector(panel, themeButtonGroup, 10);

        themeDropdownGroup = buildThemeStyleSelector("Dropdown", overlayDropdownStyle,
                value -> {
                    overlayDropdownStyle = clampOverlayStyle(value);
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(true);
                });
        addThemeSelector(panel, themeDropdownGroup, 10);

        themeToggleGroup = buildThemeStyleSelector("Toggle", overlayToggleStyle,
                value -> {
                    overlayToggleStyle = clampOverlayStyle(value);
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(true);
                });
        addThemeSelector(panel, themeToggleGroup, 10);

        themeSliderGroup = buildThemeStyleSelector("Slider", overlaySliderStyle,
                value -> {
                    overlaySliderStyle = clampOverlayStyle(value);
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(true);
                });
        addThemeSelector(panel, themeSliderGroup, 10);

        themeCardGroup = buildThemeStyleSelector("Cards", overlayCardStyle,
                value -> {
                    overlayCardStyle = clampOverlayStyle(value);
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(true);
                });
        addThemeSelector(panel, themeCardGroup, 10);
        addThemeLabel(panel,
                "Card blur and opacity apply to config cards, dialog cards, HUD Import, and Add control cards.",
                11, 0xFFB0B7C3, false, 6);

        themeCardBlurSlider = buildConfigSliderRow("Card Blur", 0, 40,
                Math.round(overlayCardBlur), " px", value -> {
                    overlayCardBlur = Math.max(0f, Math.min(40f, value));
                    saveOverlayThemeSettings();
                    scheduleThemeBackdropRefresh();
                });
        LinearLayout.LayoutParams cardBlurParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardBlurParams.topMargin = dp(8);
        panel.addView(themeCardBlurSlider.view, cardBlurParams);

        themeCardOpacitySlider = buildConfigSliderRow("Card Opacity", 0, 100,
                Math.round(overlayCardOpacity), "%", value -> {
                    overlayCardOpacity = Math.max(0f, Math.min(100f, value));
                    saveOverlayThemeSettings();
                    applyOverlayThemeChange(false);
                });
        LinearLayout.LayoutParams cardOpacityParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardOpacityParams.topMargin = dp(8);
        panel.addView(themeCardOpacitySlider.view, cardOpacityParams);

        View bottomSpacer = new View(this);
        panel.addView(bottomSpacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        updateThemePanelVisuals();
        return panel;
    }

    private void updateThemePanelVisuals() {
        int accentRgb = overlayAccent & 0x00FFFFFF;
        for (int i = 0; i < themeColorSwatches.size()
                && i < themeColorValues.size(); i++) {
            int color = themeColorValues.get(i);
            boolean selected = (color & 0x00FFFFFF) == accentRgb;
            themeColorSwatches.get(i).setBackground(roundedBackground(
                    color, dp(14),
                    selected ? 0xFFFFFFFF : 0x33FFFFFF,
                    dp(selected ? 2 : 1)));
        }
        if (themeCustomColorInput != null) {
            if (!themeCustomColorInput.hasFocus()) {
                themeCustomColorInput.setText(overlayThemeHex(overlayAccent));
            }
            styleConfigInput(themeCustomColorInput);
        }
        if (themeApplyButton != null) {
            themeApplyButton.setBackground(pressableBackground(
                    overlayElementFill(overlayButtonStyle, 0xFF242A32), dp(10),
                    overlayElementBorder(overlayButtonStyle), dp(1)));
        }
        updateThemeStyleGroup(themeSurfaceGroup, overlayMenuSurfaceStyle);
        updateThemeStyleGroup(themeButtonGroup, overlayButtonStyle);
        updateThemeStyleGroup(themeDropdownGroup, overlayDropdownStyle);
        updateThemeStyleGroup(themeToggleGroup, overlayToggleStyle);
        updateThemeStyleGroup(themeSliderGroup, overlaySliderStyle);
        updateThemeStyleGroup(themeCardGroup, overlayCardStyle);
        if (themeBlurSlider != null) {
            applySliderTheme(themeBlurSlider.seekBar);
            themeBlurSlider.setValueSilently(Math.round(overlayMenuBlur));
        }
        if (themeOpacitySlider != null) {
            applySliderTheme(themeOpacitySlider.seekBar);
            themeOpacitySlider.setValueSilently(Math.round(overlayMenuOpacity));
        }
        if (themeCardBlurSlider != null) {
            applySliderTheme(themeCardBlurSlider.seekBar);
            themeCardBlurSlider.setValueSilently(Math.round(overlayCardBlur));
        }
        if (themeCardOpacitySlider != null) {
            applySliderTheme(themeCardOpacitySlider.seekBar);
            themeCardOpacitySlider.setValueSilently(
                    Math.round(overlayCardOpacity));
        }
    }

    private void applyOverlayAccent(int color) {
        overlayAccent = 0xFF000000 | (color & 0x00FFFFFF);
        if (themeCustomColorInput != null) {
            themeCustomColorInput.setText(overlayThemeHex(overlayAccent));
        }
        saveOverlayThemeSettings();
        applyOverlayThemeChange(true);
    }

    private void applyThemeCustomColor() {
        String raw = themeCustomColorInput == null
                || themeCustomColorInput.getText() == null
                ? "" : themeCustomColorInput.getText().toString();
        Integer parsed = parseControlColor(raw);
        if (parsed == null) {
            showToast("Enter a colour like #RRGGBB or #RRGGBBAA");
            return;
        }
        applyOverlayAccent(parsed);
    }

    private void rebuildLeftControlAndHudPanels() {
        if (modeMenuLeftList == null) {
            return;
        }
        int controlIndex = leftControlPanel == null
                ? -1 : modeMenuLeftList.indexOfChild(leftControlPanel);
        int hudIndex = leftHudPanel == null
                ? -1 : modeMenuLeftList.indexOfChild(leftHudPanel);
        if (leftControlPanel != null) {
            modeMenuLeftList.removeView(leftControlPanel);
        }
        if (leftHudPanel != null) {
            modeMenuLeftList.removeView(leftHudPanel);
        }
        boolean showControl = leftMenuTabIndex == 0;
        boolean showHud = leftMenuTabIndex == 1;
        LinearLayout newControl = buildControlPanel();
        newControl.setVisibility(showControl ? View.VISIBLE : View.GONE);
        leftControlPanel = newControl;
        LinearLayout newHud = buildHudPanel();
        newHud.setVisibility(showHud ? View.VISIBLE : View.GONE);
        leftHudPanel = newHud;
        int controlInsert = controlIndex >= 0
                ? Math.min(controlIndex, modeMenuLeftList.getChildCount())
                : 0;
        modeMenuLeftList.addView(newControl, controlInsert,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        int hudInsert = hudIndex >= 0
                ? Math.min(hudIndex, modeMenuLeftList.getChildCount())
                : Math.min(1, modeMenuLeftList.getChildCount());
        modeMenuLeftList.addView(newHud, hudInsert,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void applyOverlayThemeChange(boolean rebuildMenus) {
        if (modeMenuScrim != null) {
            modeMenuScrim.setBackgroundColor(menuScrimColor());
        }
        if (modeMenuLeftBackground != null) {
            modeMenuLeftBackground.setFillColor(menuOverlayColor());
        }
        if (modeMenuRightBackground != null) {
            modeMenuRightBackground.setFillColor(menuOverlayColor());
        }
        updateThemePanelVisuals();
        updateFullbrightButton();
        updateNoDisconnectButton();
        for (PluginFeatureDef feature : pluginFeatures) {
            applyPluginFeatureVisual(feature);
        }
        updateMenuTabSelection(true, leftMenuTabIndex);
        if (rebuildMenus) {
            rebuildLeftControlAndHudPanels();
        }
        refreshBackdropBindings();
    }

    private void scheduleThemeBackdropRefresh() {
        themeHandler.removeCallbacks(themeBackdropRefreshRunnable);
        themeHandler.postDelayed(themeBackdropRefreshRunnable, 140);
    }

    private void refreshMenuBackdropForTheme() {
        if (!modeMenuOpen || modeMenuOverlay == null) {
            return;
        }
        if (overlayMenuBlur > 0f || overlayCardBlur > 0f) {
            captureMenuBackdrop(() -> {
            });
        } else {
            clearMenuBackdrop();
        }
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
        root.setClickable(true);
        root.setSoundEffectsEnabled(false);
        root.setOnTouchListener((v, event) -> handleGameMouseTouch(event));

        ImageView blurLayer = new ImageView(this);
        blurLayer.setScaleType(ImageView.ScaleType.FIT_XY);
        blurLayer.setClickable(false);
        blurLayer.setFocusable(false);
        blurLayer.setAlpha(1f);
        blurLayer.setVisibility(View.GONE);
        menuBlurLayer = blurLayer;
        root.addView(blurLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        View scrim = new View(this);
        scrim.setBackgroundColor(menuScrimColor());
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(v -> setModeMenuOpen(false));
        root.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        loadScreenTapSetting();
        loadControlPresets();
        initHudItems();
        controlOverlayLayer = new FrameLayout(this);
        controlOverlayLayer.setClipChildren(false);
        // Empty touches inside the control layer must still start the look
        // gesture. Without this, holding the joystick first makes Android route
        // a second finger to the already-active controlOverlayLayer branch
        // (because it owns the joystick touch target), so the sibling
        // gameTouchCatcher never sees the look finger.
        controlOverlayLayer.setOnTouchListener((v, event) -> handleGameMouseTouch(event));
        controlOverlayLayer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                positionAllControlViews());
        root.addView(controlOverlayLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        hudOverlayLayer = new FrameLayout(this);
        hudOverlayLayer.setClipChildren(false);
        hudOverlayLayer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                positionAllHudViews());
        root.addView(hudOverlayLayer, new FrameLayout.LayoutParams(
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
        leftSidebar.setGravity(Gravity.TOP);
        leftSidebar.setPadding(dp(14), dp(14), dp(12), dp(14));
        leftSidebar.setBackground(modeMenuLeftBackground);
        leftSidebar.setElevation(dp(12));
        leftSidebar.setClickable(true);
        leftSidebar.setVisibility(View.GONE);
        LinearLayout.LayoutParams leftTabParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        leftTabParams.bottomMargin = dp(10);
        leftSidebar.addView(menuTabsRow(true), leftTabParams);

        LinearLayout rightSidebar = new LinearLayout(this);
        rightSidebar.setOrientation(LinearLayout.VERTICAL);
        rightSidebar.setGravity(Gravity.TOP);
        rightSidebar.setPadding(dp(12), dp(14), dp(14), dp(14));
        rightSidebar.setBackground(modeMenuRightBackground);
        rightSidebar.setElevation(dp(12));
        rightSidebar.setClickable(true);
        rightSidebar.setVisibility(View.GONE);
        LinearLayout.LayoutParams rightTabParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rightTabParams.bottomMargin = dp(10);
        rightSidebar.addView(menuTabsRow(false), rightTabParams);

        ArrayList<String> leftBuiltins = new ArrayList<>();
        ArrayList<String> rightBuiltins = new ArrayList<>(Arrays.asList(
                "Fullbright", "No disconnect"));

        LinearLayout leftList = new LinearLayout(this);
        modeMenuLeftList = leftList;
        leftList.setOrientation(LinearLayout.VERTICAL);
        leftList.setGravity(Gravity.TOP);
        leftControlPanel = buildControlPanel();
        leftHudPanel = buildHudPanel();
        leftHudPanel.setVisibility(View.GONE);
        leftThemePanel = buildThemePanel();
        leftThemePanel.setVisibility(View.GONE);
        leftFeaturePanel = new LinearLayout(this);
        modeMenuLeftFeatures = leftFeaturePanel;
        leftFeaturePanel.setOrientation(LinearLayout.VERTICAL);
        leftFeaturePanel.setGravity(Gravity.CENTER_VERTICAL);
        leftFeaturePanel.setVisibility(View.GONE);
        leftList.addView(leftControlPanel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftList.addView(leftHudPanel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftList.addView(leftThemePanel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftList.addView(leftFeaturePanel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView leftScroll = new ScrollView(this);
        leftScroll.setFillViewport(true);
        leftScroll.setVerticalScrollBarEnabled(false);
        leftScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        leftScroll.addView(leftList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        leftSidebar.addView(leftScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout rightList = new LinearLayout(this);
        modeMenuRightList = rightList;
        rightList.setOrientation(LinearLayout.VERTICAL);
        rightList.setGravity(Gravity.TOP);
        ScrollView rightScroll = new ScrollView(this);
        rightScroll.setFillViewport(true);
        rightScroll.setVerticalScrollBarEnabled(false);
        rightScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        rightScroll.addView(rightList, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        rightSidebar.addView(rightScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        for (int i = 0; i < leftBuiltins.size(); i++) {
            View featureView = menuFeatureButton(leftBuiltins.get(i));
            LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            if (i > 0) {
                featureParams.topMargin = dp(9);
            }
            leftFeaturePanel.addView(featureView, featureParams);
        }
        for (int i = 0; i < rightBuiltins.size(); i++) {
            View featureView;
            if (i == 0) {
                fullbrightButton = menuToggleRow("Fullbright");
                fullbrightSwitch = (Switch) fullbrightButton.getTag();
                fullbrightButton.setOnClickListener(v -> toggleFullbright());
                featureView = fullbrightButton;
            } else if (i == 1) {
                noDisconnectButton = menuToggleRow("No disconnect");
                noDisconnectSwitch = (Switch) noDisconnectButton.getTag();
                noDisconnectButton.setOnClickListener(v -> toggleNoDisconnect());
                featureView = noDisconnectButton;
            } else {
                featureView = menuFeatureButton(rightBuiltins.get(i));
            }
            LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            if (i > 0) {
                featureParams.topMargin = dp(9);
            }
            rightList.addView(featureView, featureParams);
        }
        boolean savedNoDisconnect = getSharedPreferences(
                "ksmcl_menu", MODE_PRIVATE).getBoolean("no_disconnect", false);
        setNoDisconnectState(savedNoDisconnect, false);
        int autoPluginIndex = 0;
        for (PluginFeatureDef feature : pluginFeatures) {
            boolean useLeft;
            if (feature.side.equals("left")) {
                useLeft = true;
            } else if (feature.side.equals("right")) {
                useLeft = false;
            } else {
                useLeft = (autoPluginIndex & 1) == 0;
            }
            autoPluginIndex++;
            View featureView = buildPluginFeatureView(feature);
            LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            featureParams.topMargin = dp(9);
            if (useLeft) {
                leftFeaturePanel.addView(featureView, featureParams);
            } else {
                rightList.addView(featureView, featureParams);
            }
        }
        updateMenuTabSelection(true, 0);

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

        controlEditorTopBar = buildControlEditorTopBar();
        controlEditorTopBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams editorBarParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        editorBarParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        editorBarParams.topMargin = dp(10);
        makeToolbarMovable(controlEditorTopBar);
        root.addView(controlEditorTopBar, editorBarParams);

        hudEditorTopBar = buildHudEditorTopBar();
        hudEditorTopBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams hudEditorBarParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hudEditorBarParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        hudEditorBarParams.topMargin = dp(10);
        makeToolbarMovable(hudEditorTopBar);
        root.addView(hudEditorTopBar, hudEditorBarParams);

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                if (v.getPaddingLeft() != ime.left
                        || v.getPaddingTop() != ime.top
                        || v.getPaddingRight() != ime.right
                        || v.getPaddingBottom() != ime.bottom) {
                    v.setPadding(ime.left, ime.top, ime.right, ime.bottom);
                }
            }
            return insets;
        });
        modeMenuOverlay = root;
        modeMenuScrim = scrim;
        modeMenuLeft = leftSidebar;
        modeMenuRight = rightSidebar;
        modeMenuButton = button;
        // Attach directly to the window decor so the overlay always spans the
        // whole visible screen. Adding to the AppCompat content view can clip
        // controls once they are dragged below the content area.
        View decorView = getWindow() != null ? getWindow().getDecorView() : null;
        if (decorView instanceof ViewGroup) {
            ViewGroup decorGroup = (ViewGroup) decorView;
            decorGroup.addView(root, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            root.bringToFront();
        } else {
            addContentView(root, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }
        root.requestApplyInsets();
        renderControlOverlay();
        renderHudOverlay();
        controlVisibilityHandler.removeCallbacks(controlVisibilityRunnable);
        controlVisibilityHandler.post(controlVisibilityRunnable);
        hudStatsHandler.removeCallbacks(hudStatsRunnable);
        hudStatsHandler.post(hudStatsRunnable);
        updateHudFpsTracking();
        preloadPluginScripts();
        root.postDelayed(this::forceKeyboardMouseInputMode, 600);
        root.postDelayed(this::forceKeyboardMouseInputMode, 2000);
    }

    private native int nativeSetFullbright(boolean enabled);
    private native int nativeInstallFpsHook();
    private native long nativeGetFrameCount();
    private native int nativeInstallInventoryHook();
    private native String nativeReadInventory();

    private void updateFullbrightButton() {
        if (fullbrightButton == null) {
            return;
        }
        if (fullbrightSwitch != null) {
            fullbrightSwitch.setChecked(fullbrightEnabled);
        }
        fullbrightButton.setBackground(pressableBackground(
                overlayToggleRowFill(fullbrightEnabled), dp(10), 0, 0));
    }

    private void toggleFullbright() {
        setFullbrightState(!fullbrightEnabled, true);
    }

    private void updateNoDisconnectButton() {
        if (noDisconnectButton == null) {
            return;
        }
        if (noDisconnectSwitch != null) {
            noDisconnectSwitch.setChecked(noDisconnectEnabled);
        }
        noDisconnectButton.setBackground(pressableBackground(
                overlayToggleRowFill(noDisconnectEnabled), dp(10), 0, 0));
    }

    private void toggleNoDisconnect() {
        setNoDisconnectState(!noDisconnectEnabled, true);
    }

    private void setNoDisconnectState(boolean next, boolean announce) {
        try {
            setLeviKeepRunningInBackground(next);
        } catch (Throwable error) {
            Log.w(TAG, "No disconnect toggle failed", error);
            showToast("No disconnect is not supported");
            return;
        }
        noDisconnectEnabled = next;
        getSharedPreferences("ksmcl_menu", MODE_PRIVATE)
                .edit()
                .putBoolean("no_disconnect", next)
                .apply();
        updateNoDisconnectButton();
        if (announce) {
            showToast(noDisconnectEnabled
                    ? "No disconnect enabled"
                    : "No disconnect disabled");
        }
    }

    private boolean setFullbrightState(boolean next, boolean announce) {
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
            showToast("Fullbright is not supported for this version");
            return false;
        }
        fullbrightEnabled = next && hooks > 0;
        updateFullbrightButton();
        if (announce) {
            showToast(fullbrightEnabled ? "Fullbright enabled" : "Fullbright disabled");
        }
        return true;
    }

    private void setModeMenuOpen(boolean open) {
        if (!open) {
            setControlDropdownOpen(false);
            closeActiveModeDialog();
            closeAddControlMenu();
        }
        modeMenuOpen = open;
        if (open) {
            releaseSyntheticTouchMouse();
        }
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
        if (menuBlurLayer != null) {
            menuBlurLayer.animate().cancel();
        }
        if (open) {
            scrim.setVisibility(View.GONE);
            left.setVisibility(View.GONE);
            right.setVisibility(View.GONE);
            if (menuBlurLayer != null) {
                menuBlurLayer.setVisibility(View.GONE);
                menuBlurLayer.setAlpha(1f);
            }
            Runnable start = () -> {
                if (modeMenuOpen && token == menuCaptureToken) {
                    animateMenuOpen(scrim, left, right);
                }
            };
            if (overlayMenuBlur > 0f || overlayCardBlur > 0f) {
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
        if (menuBlurLayer != null) {
            menuBlurLayer.animate().cancel();
            if (menuBlurLayer.getVisibility() == View.VISIBLE) {
                menuBlurLayer.setAlpha(0f);
                menuBlurLayer.animate()
                        .alpha(1f)
                        .setDuration(180)
                        .setInterpolator(new DecelerateInterpolator())
                        .start();
            }
        }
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
        final View blurLayer = menuBlurLayer;
        if (blurLayer != null) {
            blurLayer.animate().cancel();
            if (blurLayer.getVisibility() == View.VISIBLE) {
                blurLayer.animate()
                        .alpha(0f)
                        .setDuration(180)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> {
                            if (!modeMenuOpen && blurLayer == menuBlurLayer) {
                                blurLayer.setVisibility(View.GONE);
                                blurLayer.setAlpha(1f);
                            }
                        })
                        .start();
            }
        }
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

    private static void recycleBackdropBitmap(Bitmap bitmap, Bitmap keepA,
            Bitmap keepB) {
        if (bitmap != null && bitmap != keepA && bitmap != keepB
                && !bitmap.isRecycled()) {
            bitmap.recycle();
        }
    }

    private void clearMenuBackdrop() {
        Bitmap old = currentBackdropBitmap;
        Bitmap oldCard = currentCardBackdropBitmap;
        currentBackdropBitmap = null;
        currentCardBackdropBitmap = null;
        if (menuBlurLayer != null) {
            menuBlurLayer.animate().cancel();
            menuBlurLayer.setImageDrawable(null);
            menuBlurLayer.setAlpha(1f);
            menuBlurLayer.setVisibility(View.GONE);
        }
        if (modeMenuLeftBackground != null) {
            modeMenuLeftBackground.setBackdrop(null, 0f, 0f, 1f, 1f);
        }
        if (modeMenuRightBackground != null) {
            modeMenuRightBackground.setBackdrop(null, 0f, 0f, 1f, 1f);
        }
        refreshBackdropBindings();
        recycleBackdropBitmap(old, null, null);
        recycleBackdropBitmap(oldCard, old, null);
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
        handler.postDelayed(safeReady, 360);
        SurfaceView surfaceView = mSurfaceView;
        if (surfaceView != null && surfaceView.getWidth() > 0
                && surfaceView.getHeight() > 0
                && surfaceView.getHolder() != null
                && surfaceView.getHolder().getSurface() != null
                && surfaceView.getHolder().getSurface().isValid()) {
            try {
                final Bitmap capture = Bitmap.createBitmap(
                        surfaceView.getWidth(), surfaceView.getHeight(),
                        Bitmap.Config.ARGB_8888);
                PixelCopy.request(surfaceView, capture, result -> {
                    if (result == PixelCopy.SUCCESS) {
                        blurCapturedBackdrop(capture, bitmapWidth, bitmapHeight,
                                handler, safeReady);
                    } else {
                        if (!capture.isRecycled()) {
                            capture.recycle();
                        }
                        captureWindowBackdrop(window, bitmapWidth, bitmapHeight,
                                handler, safeReady);
                    }
                }, handler);
                return;
            } catch (Throwable error) {
                Log.w(TAG, "Mode menu surface capture failed", error);
            }
        }
        captureWindowBackdrop(window, bitmapWidth, bitmapHeight, handler, safeReady);
    }

    private void captureWindowBackdrop(Window window, int bitmapWidth,
            int bitmapHeight, Handler handler, Runnable safeReady) {
        try {
            FrameLayout overlay = modeMenuOverlay;
            int captureWidth = overlay != null && overlay.getWidth() > 0
                    ? overlay.getWidth()
                    : getResources().getDisplayMetrics().widthPixels;
            int captureHeight = overlay != null && overlay.getHeight() > 0
                    ? overlay.getHeight()
                    : getResources().getDisplayMetrics().heightPixels;
            final Bitmap capture = Bitmap.createBitmap(
                    Math.max(1, captureWidth), Math.max(1, captureHeight),
                    Bitmap.Config.ARGB_8888);
            PixelCopy.request(window, capture, result -> {
                if (result != PixelCopy.SUCCESS) {
                    if (!capture.isRecycled()) {
                        capture.recycle();
                    }
                    handler.post(safeReady);
                    return;
                }
                blurCapturedBackdrop(capture, bitmapWidth, bitmapHeight,
                        handler, safeReady);
            }, handler);
        } catch (Throwable error) {
            Log.w(TAG, "Mode menu backdrop capture failed", error);
            handler.post(safeReady);
        }
    }

    private void blurCapturedBackdrop(Bitmap capture, int bitmapWidth,
            int bitmapHeight, Handler handler, Runnable safeReady) {
        if (capture == null || capture.isRecycled()) {
            handler.post(safeReady);
            return;
        }
        final float density = getResources().getDisplayMetrics().density;
        final float menuRadius = overlayMenuBlur * density / 4f;
        final float cardRadius = overlayCardBlur * density / 4f;
        final boolean needMenu = overlayMenuBlur > 0f;
        final boolean needCard = overlayCardBlur > 0f;
        new Thread(() -> {
            Bitmap source = capture;
            try {
                if (capture.getWidth() != bitmapWidth
                        || capture.getHeight() != bitmapHeight) {
                    source = Bitmap.createScaledBitmap(
                            capture, bitmapWidth, bitmapHeight, true);
                    if (source != capture) {
                        capture.recycle();
                    }
                }
            } catch (Throwable error) {
                Log.w(TAG, "Mode menu backdrop scale failed", error);
                if (!capture.isRecycled()) {
                    capture.recycle();
                }
                handler.post(safeReady);
                return;
            }
            Bitmap menuBitmap = null;
            Bitmap cardBitmap = null;
            try {
                if (needMenu) {
                    Bitmap copy = source.copy(Bitmap.Config.ARGB_8888, true);
                    if (copy != null) {
                        menuBitmap = blurBitmap(copy, menuRadius);
                    }
                }
                if (needCard) {
                    Bitmap copy = source.copy(Bitmap.Config.ARGB_8888, true);
                    if (copy != null) {
                        cardBitmap = blurBitmap(copy, cardRadius);
                    }
                }
            } catch (Throwable error) {
                Log.w(TAG, "Mode menu backdrop blur failed", error);
            }
            if (!source.isRecycled()) {
                source.recycle();
            }
            final Bitmap menuResult = menuBitmap;
            final Bitmap cardResult = cardBitmap;
            handler.post(() -> {
                if (modeMenuOpen && !isFinishing() && !isDestroyed()) {
                    applyMenuBackdrop(menuResult, cardResult);
                } else {
                    recycleBackdropBitmap(menuResult, null, null);
                    recycleBackdropBitmap(cardResult, menuResult, null);
                }
                safeReady.run();
            });
        }, "KsMenuBlur").start();
    }

    private void applyMenuBackdrop(Bitmap menuBlurred, Bitmap cardBlurred) {
        if ((menuBlurred == null && cardBlurred == null)
                || modeMenuOverlay == null) {
            recycleBackdropBitmap(menuBlurred, null, null);
            recycleBackdropBitmap(cardBlurred, menuBlurred, null);
            return;
        }
        Bitmap old = currentBackdropBitmap;
        Bitmap oldCard = currentCardBackdropBitmap;
        currentBackdropBitmap = menuBlurred;
        currentCardBackdropBitmap = cardBlurred;
        int rootWidth = modeMenuOverlay.getWidth();
        int rootHeight = modeMenuOverlay.getHeight();
        if (rootWidth <= 0 || rootHeight <= 0) {
            rootWidth = getResources().getDisplayMetrics().widthPixels;
            rootHeight = getResources().getDisplayMetrics().heightPixels;
        }
        if (menuBlurLayer != null) {
            if (menuBlurred != null) {
                float leftX = dp(8);
                float rightX = Math.max(leftX,
                        rootWidth - dp(8) - modeMenuSidebarWidth);
                menuBlurLayer.setImageDrawable(new SidebarBlurDrawable(
                        menuBlurred, dp(10), modeMenuSidebarWidth,
                        Math.max(1f, rootHeight - dp(20)), dp(18),
                        leftX, rightX));
                menuBlurLayer.setAlpha(1f);
                menuBlurLayer.setVisibility(View.VISIBLE);
            } else {
                menuBlurLayer.setImageDrawable(null);
                menuBlurLayer.setAlpha(1f);
                menuBlurLayer.setVisibility(View.GONE);
            }
        }
        if (modeMenuLeftBackground != null) {
            modeMenuLeftBackground.setBackdrop(null, 0f, 0f, 1f, 1f);
        }
        if (modeMenuRightBackground != null) {
            modeMenuRightBackground.setBackdrop(null, 0f, 0f, 1f, 1f);
        }
        refreshBackdropBindings();
        recycleBackdropBitmap(old, menuBlurred, cardBlurred);
        recycleBackdropBitmap(oldCard, menuBlurred, cardBlurred);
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

    private static final class SidebarBlurDrawable extends Drawable {
        private final Paint bitmapPaint =
                new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final BitmapShader shader;
        private final Matrix shaderMatrix = new Matrix();
        private final RectF leftRect = new RectF();
        private final RectF rightRect = new RectF();
        private final float[] leftRadii;
        private final float[] rightRadii;
        private final Path clipPath = new Path();
        private final float bitmapWidth;
        private final float bitmapHeight;

        SidebarBlurDrawable(Bitmap bitmap, float topMargin,
                float panelWidth, float panelHeight, float radius,
                float leftX, float rightX) {
            bitmapWidth = Math.max(1f, bitmap.getWidth());
            bitmapHeight = Math.max(1f, bitmap.getHeight());
            shader = new BitmapShader(bitmap,
                    Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            bitmapPaint.setShader(shader);
            leftRect.set(leftX, topMargin, leftX + panelWidth,
                    topMargin + panelHeight);
            rightRect.set(rightX, topMargin, rightX + panelWidth,
                    topMargin + panelHeight);
            leftRadii = new float[] {0, 0, radius, radius,
                    radius, radius, 0, 0};
            rightRadii = new float[] {radius, radius, 0, 0,
                    0, 0, radius, radius};
        }

        @Override
        public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty()) {
                return;
            }
            float scaleX = bounds.width() / bitmapWidth;
            float scaleY = bounds.height() / bitmapHeight;
            shaderMatrix.reset();
            shaderMatrix.setScale(scaleX, scaleY);
            shaderMatrix.postTranslate(bounds.left, bounds.top);
            shader.setLocalMatrix(shaderMatrix);
            int save = canvas.save();
            clipPath.reset();
            clipPath.addRoundRect(leftRect, leftRadii, Path.Direction.CW);
            canvas.clipPath(clipPath);
            canvas.drawRect(bounds, bitmapPaint);
            canvas.restoreToCount(save);
            save = canvas.save();
            clipPath.reset();
            clipPath.addRoundRect(rightRect, rightRadii, Path.Direction.CW);
            canvas.clipPath(clipPath);
            canvas.drawRect(bounds, bitmapPaint);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
            bitmapPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            bitmapPaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static final class SidebarBackdropDrawable extends Drawable {
        private final float[] radii;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final Path strokePath = new Path();
        private final Matrix shaderMatrix = new Matrix();
        private final RectF drawRect = new RectF();
        private final RectF strokeRect = new RectF();
        private final float strokeWidth;
        private boolean cardSurface;
        private Bitmap backdrop;
        private BitmapShader shader;
        private float srcLeft;
        private float srcTop;
        private float srcWidth = 1f;
        private float srcHeight = 1f;

        SidebarBackdropDrawable(boolean leftSide, float cornerRadius, int fillColor) {
            this(leftSide
                            ? new float[] {0, 0, cornerRadius, cornerRadius,
                                    cornerRadius, cornerRadius, 0, 0}
                            : new float[] {cornerRadius, cornerRadius, 0, 0,
                                    0, 0, cornerRadius, cornerRadius},
                    fillColor, 0, 0);
        }

        SidebarBackdropDrawable(float cornerRadius, int fillColor,
                int strokeColor, int strokeWidthPx) {
            this(new float[] {cornerRadius, cornerRadius, cornerRadius, cornerRadius,
                            cornerRadius, cornerRadius, cornerRadius, cornerRadius},
                    fillColor, strokeColor, strokeWidthPx);
        }

        private SidebarBackdropDrawable(float[] radii, int fillColor,
                int strokeColor, int strokeWidthPx) {
            this.radii = radii;
            fillPaint.setColor(fillColor);
            fillPaint.setStyle(Paint.Style.FILL);
            strokeWidth = Math.max(0, strokeWidthPx);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setColor(strokeColor);
            strokePaint.setStrokeWidth(strokeWidth);
        }

        void setFillColor(int color) {
            fillPaint.setColor(color);
            invalidateSelf();
        }

        void setStrokeColor(int color) {
            strokePaint.setColor(color);
            invalidateSelf();
        }

        void setCardSurface(boolean cardSurface) {
            this.cardSurface = cardSurface;
        }

        boolean isCardSurface() {
            return cardSurface;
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
            clipPath.addRoundRect(drawRect, radii, Path.Direction.CW);
            int save = canvas.save();
            canvas.clipPath(clipPath);
            if (backdrop != null && shader != null
                    && backdrop.getWidth() > 0 && backdrop.getHeight() > 0) {
                float bw = backdrop.getWidth();
                float bh = backdrop.getHeight();
                float sourceLeft = srcLeft * bw;
                float sourceTop = srcTop * bh;
                float sourceW = Math.max(1f, srcWidth * bw);
                float sourceH = Math.max(1f, srcHeight * bh);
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
            if (strokeWidth > 0f) {
                strokeRect.set(drawRect);
                float inset = strokeWidth / 2f;
                strokeRect.inset(inset, inset);
                strokePath.reset();
                strokePath.addRoundRect(strokeRect, radii, Path.Direction.CW);
                canvas.drawPath(strokePath, strokePaint);
            }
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
        controlVisibilityHandler.removeCallbacks(controlVisibilityRunnable);
        hudStatsHandler.removeCallbacks(hudStatsRunnable);
        hudFpsTracking = false;
        try {
            setLeviKeepRunningInBackground(false);
        } catch (Throwable ignored) {
        }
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
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_IMPORT_CONTROL_PRESET) {
            if (resultCode == android.app.Activity.RESULT_OK
                    && data != null && data.getData() != null) {
                handleControlPresetImport(data.getData());
            }
            return;
        }
        if (requestCode == REQUEST_EXPORT_CONTROL_PRESET) {
            String json = pendingExportControlJson;
            String name = pendingExportControlName;
            pendingExportControlJson = null;
            pendingExportControlName = null;
            if (resultCode == android.app.Activity.RESULT_OK
                    && data != null && data.getData() != null && json != null) {
                try (OutputStream out = getContentResolver()
                        .openOutputStream(data.getData())) {
                    if (out == null) {
                        throw new IOException("Unable to open export file");
                    }
                    out.write(json.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    showToast("Downloaded " + (name == null ? "control" : name));
                } catch (Throwable error) {
                    Log.w(TAG, "Unable to write exported control", error);
                    showToast("Unable to download control");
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
        if (modeMenuOverlay != null) {
            modeMenuOverlay.postDelayed(this::forceKeyboardMouseInputMode, 400);
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            SystemUi.hideSystemBars(this);
            if (modeMenuOverlay != null) {
                modeMenuOverlay.postDelayed(this::forceKeyboardMouseInputMode, 300);
            }
        }
    }

    @Override
    public void lockCursor() {
        nativeCursorLocked = true;
        super.lockCursor();
    }

    @Override
    public void unlockCursor() {
        nativeCursorLocked = false;
        super.unlockCursor();
    }

    @Override
    public void onPause() {
        Log.i(TAG, "GameHostActivity.onPause");
        releaseSyntheticTouchMouse();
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
