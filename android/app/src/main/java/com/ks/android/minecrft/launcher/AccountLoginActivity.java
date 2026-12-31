package com.ks.android.minecrft.launcher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;

import org.levimc.launcher.core.auth.MsftAccountStore;
import org.levimc.launcher.core.auth.MsftAuthManager;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

/** Adds a Microsoft account using an in-app Microsoft sign-in WebView. */
public class AccountLoginActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicLong generation = new AtomicLong();
    private Future<?> loginTask;

    private WebView webView;
    private TextView statusText;
    private TextView retryButton;
    private String authState;
    private boolean redirectHandled;
    private boolean completed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            SystemUi.hideSystemBars(this);
            buildUi();
            startWebLogin();
        } catch (Throwable error) {
            showFallback(error);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            cancelLogin();
            super.onBackPressed();
        }
    }

    private void showFallback(Throwable error) {
        try {
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setGravity(Gravity.CENTER);
            root.setBackgroundColor(Color.BLACK);
            root.setPadding(dp(24), dp(24), dp(24), dp(24));
            TextView message = new TextView(this);
            message.setText("Microsoft sign-in could not be opened.\n" + error.getMessage());
            message.setTextColor(Color.WHITE);
            message.setTextSize(16);
            message.setGravity(Gravity.CENTER);
            root.addView(message);
            setContentView(root);
        } catch (Throwable ignored) {
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        SystemUi.hideSystemBars(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            SystemUi.hideSystemBars(this);
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(18), dp(12), dp(18), dp(8));

        TextView backButton = new TextView(this);
        backButton.setText("<");
        backButton.setTextColor(Color.BLACK);
        backButton.setTextSize(24);
        backButton.setTypeface(Typeface.DEFAULT_BOLD);
        backButton.setGravity(Gravity.CENTER);
        backButton.setBackground(buttonBackground(Color.WHITE, Color.WHITE));
        backButton.setOnClickListener(v -> {
            cancelLogin();
            finish();
        });
        topBar.addView(backButton, new LinearLayout.LayoutParams(dp(44), dp(44)));

        TextView title = new TextView(this);
        title.setText("Microsoft Sign In");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.leftMargin = dp(12);
        topBar.addView(title, titleParams);

        retryButton = new TextView(this);
        retryButton.setText("Retry");
        retryButton.setTextColor(Color.WHITE);
        retryButton.setTextSize(14);
        retryButton.setGravity(Gravity.CENTER);
        retryButton.setBackground(buttonBackground(0xFF333333, 0xFF666666));
        retryButton.setVisibility(View.GONE);
        retryButton.setOnClickListener(v -> startWebLogin());
        topBar.addView(retryButton, new LinearLayout.LayoutParams(dp(82), dp(40)));
        root.addView(topBar);

        statusText = new TextView(this);
        statusText.setText("Loading Microsoft sign-in...");
        statusText.setTextColor(0xFFCCCCCC);
        statusText.setTextSize(13);
        statusText.setPadding(dp(18), 0, dp(18), dp(8));
        root.addView(statusText);

        FrameLayout webFrame = new FrameLayout(this);
        GradientDrawable frameBackground = new GradientDrawable();
        frameBackground.setColor(Color.BLACK);
        frameBackground.setCornerRadius(dp(5));
        frameBackground.setStroke(dp(1), 0xFF666666);
        webFrame.setBackground(frameBackground);
        webFrame.setPadding(dp(1), dp(1), dp(1), dp(1));
        LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        frameParams.leftMargin = dp(18);
        frameParams.rightMargin = dp(18);
        frameParams.bottomMargin = dp(18);

        try {
            configureWebView();
            webFrame.addView(webView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } catch (Throwable error) {
            showError("Microsoft sign-in is unavailable on this device.");
        }
        root.addView(webFrame, frameParams);
        setContentView(root);
    }

    private GradientDrawable buttonBackground(int fill, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(dp(5));
        background.setStroke(dp(1), stroke);
        return background;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView() {
        webView = new WebView(this);
        webView.setBackgroundColor(Color.WHITE);

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSafeBrowsingEnabled(true);

        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleWebNavigation(url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request != null && request.getUrl() != null
                        ? request.getUrl().toString()
                        : null;
                return handleWebNavigation(url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (!redirectHandled && !completed) {
                    statusText.setText("Sign in with your Microsoft account");
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame() && !redirectHandled) {
                    String message = error != null && error.getDescription() != null
                            ? error.getDescription().toString()
                            : "Unable to load Microsoft sign-in";
                    showError(message);
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                showError("A secure connection to Microsoft could not be established.");
            }
        });
    }

    private void startWebLogin() {
        cancelLogin();
        completed = false;
        redirectHandled = false;
        authState = UUID.randomUUID().toString().replace("-", "");
        runOnUiThread(() -> {
            if (retryButton != null) {
                retryButton.setVisibility(View.GONE);
            }
            if (statusText != null) {
                statusText.setText("Loading Microsoft sign-in...");
            }
        });
        if (webView == null) {
            showError("Microsoft sign-in is unavailable on this device.");
            return;
        }
        webView.stopLoading();
        webView.loadUrl(MsftAuthManager.buildAuthorizeUrl(authState));
    }

    private boolean handleWebNavigation(String url) {
        if (TextUtils.isEmpty(url)) {
            return false;
        }
        Uri current = Uri.parse(url);
        Uri redirect = Uri.parse(MsftAuthManager.getAppConfig().getRedirectUri());
        boolean matches = TextUtils.equals(current.getScheme(), redirect.getScheme())
                && TextUtils.equals(current.getHost(), redirect.getHost())
                && TextUtils.equals(current.getPath(), redirect.getPath());
        if (!matches) {
            return false;
        }
        if (!redirectHandled) {
            redirectHandled = true;
            handleWebRedirect(url);
        }
        return true;
    }

    private void handleWebRedirect(String url) {
        if (completed) {
            return;
        }
        Uri uri = Uri.parse(url);
        String returnedState = uri.getQueryParameter("state");
        String error = uri.getQueryParameter("error");
        String errorDescription = uri.getQueryParameter("error_description");
        String code = uri.getQueryParameter("code");

        if (!TextUtils.equals(authState, returnedState)) {
            showError("Microsoft sign-in returned an invalid response.");
            return;
        }
        if (!TextUtils.isEmpty(error)) {
            showError(!TextUtils.isEmpty(errorDescription) ? errorDescription : error);
            return;
        }
        if (TextUtils.isEmpty(code)) {
            showError("Microsoft did not return a sign-in code.");
            return;
        }

        if (webView != null) {
            webView.stopLoading();
        }
        showStatus("Signing in and saving account...");

        long currentGeneration = generation.get();
        loginTask = executor.submit(() -> {
            try {
                BedrockAuthManager authManager = MsftAuthManager.loginWithCode(code);
                if (!isCurrent(currentGeneration)) {
                    return;
                }
                runOnUiThread(() -> {
                    if (isCurrent(currentGeneration)) {
                        showStatus("Fetching Minecraft account...");
                    }
                });
                MsftAccountStore.MsftAccount account = MsftAuthManager.saveAccountAndActivateWithRetry(
                        getApplicationContext(),
                        authManager,
                        () -> !isCurrent(currentGeneration),
                        () -> runOnUiThread(() -> {
                            if (isCurrent(currentGeneration)) {
                                showStatus("Reconnecting to Microsoft...");
                            }
                        })
                );
                if (!isCurrent(currentGeneration)) {
                    return;
                }
                MsftAuthManager.ensureLauncherManagedLoginEnabled(getApplicationContext());
                String name = !TextUtils.isEmpty(account.minecraftUsername)
                        ? account.minecraftUsername
                        : (!TextUtils.isEmpty(account.xboxGamertag) ? account.xboxGamertag : "Account");
                runOnUiThread(() -> {
                    if (!isCurrent(currentGeneration)) {
                        return;
                    }
                    completed = true;
                    showStatus("Added account: " + name);
                    KsHost.emit(5, name);
                    Toast.makeText(this, "Added account: " + name, Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                });
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } catch (Exception error2) {
                if (!isCurrent(currentGeneration)) {
                    return;
                }
                showError(MsftAuthManager.describeError(error2));
            }
        });
    }

    private void showStatus(String message) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) {
                statusText.setText(message);
            }
        });
    }

    private void showError(String message) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            statusText.setText(message);
            if (retryButton != null) {
                retryButton.setVisibility(View.VISIBLE);
            }
        });
    }

    private boolean isCurrent(long value) {
        return value == generation.get() && !isFinishing() && !isDestroyed();
    }

    private void cancelLogin() {
        generation.incrementAndGet();
        Future<?> task = loginTask;
        loginTask = null;
        if (task != null) {
            task.cancel(true);
        }
        if (webView != null) {
            webView.stopLoading();
        }
    }

    @Override
    protected void onDestroy() {
        cancelLogin();
        executor.shutdownNow();
        if (webView != null) {
            ViewGroup parent = (ViewGroup) webView.getParent();
            if (parent != null) {
                parent.removeView(webView);
            }
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.loadUrl("about:blank");
            webView.clearHistory();
            webView.removeAllViews();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
