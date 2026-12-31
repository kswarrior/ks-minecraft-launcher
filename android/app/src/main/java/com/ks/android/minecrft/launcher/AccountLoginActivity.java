package com.ks.android.minecrft.launcher;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.minecraftauth.msa.model.MsaDeviceCode;

import org.levimc.launcher.core.auth.MsftAccountStore;
import org.levimc.launcher.core.auth.MsftAuthManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Adds a Microsoft account using the Microsoft device-code sign-in flow. */
public class AccountLoginActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicLong generation = new AtomicLong();
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private TextView statusText;
    private TextView codeText;
    private TextView hintText;
    private Button primaryButton;
    private Button copyButton;
    private MsaDeviceCode deviceCode;
    private Future<?> loginTask;
    private boolean failed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SystemUi.hideSystemBars(this);
        buildUi();
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                cancelLogin();
                finish();
            }
        });
        startLogin();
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
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(android.graphics.Color.BLACK);
        int padding = dp(24);
        root.setPadding(padding, padding, padding, padding);

        TextView title = new TextView(this);
        title.setText("Add Microsoft Account");
        title.setTextColor(android.graphics.Color.WHITE);
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        statusText = new TextView(this);
        statusText.setText("Requesting sign-in code...");
        statusText.setTextColor(0xFFCCCCCC);
        statusText.setTextSize(15);
        statusText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = dp(12);
        root.addView(statusText, statusParams);

        codeText = new TextView(this);
        codeText.setText("");
        codeText.setTextColor(android.graphics.Color.WHITE);
        codeText.setTextSize(34);
        codeText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        codeText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        codeParams.topMargin = dp(16);
        root.addView(codeText, codeParams);

        hintText = new TextView(this);
        hintText.setText("");
        hintText.setTextColor(0xFFBBBBBB);
        hintText.setTextSize(13);
        hintText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(8);
        root.addView(hintText, hintParams);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonsParams.topMargin = dp(20);

        primaryButton = makeButton("Open Microsoft Login", true);
        primaryButton.setOnClickListener(v -> {
            if (failed) {
                startLogin();
            } else {
                openLoginPage();
            }
        });
        buttons.addView(primaryButton);

        copyButton = makeButton("Copy Code", true);
        copyButton.setEnabled(false);
        copyButton.setOnClickListener(v -> copyCode());
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        copyParams.leftMargin = dp(10);
        buttons.addView(copyButton, copyParams);

        Button cancelButton = makeButton("Cancel", false);
        cancelButton.setOnClickListener(v -> {
            cancelLogin();
            finish();
        });
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cancelParams.leftMargin = dp(10);
        buttons.addView(cancelButton, cancelParams);
        root.addView(buttons, buttonsParams);
        setContentView(root);
    }

    private Button makeButton(String label, boolean primary) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(primary ? android.graphics.Color.BLACK : android.graphics.Color.WHITE);
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(5));
        if (primary) {
            background.setColor(android.graphics.Color.WHITE);
        } else {
            background.setColor(0xFF333333);
            background.setStroke(dp(1), 0xFF666666);
        }
        button.setBackground(background);
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void startLogin() {
        cancelLogin();
        long currentGeneration = generation.incrementAndGet();
        cancelled.set(false);
        failed = false;
        deviceCode = null;
        statusText.setText("Requesting sign-in code...");
        codeText.setText("");
        hintText.setText("");
        copyButton.setEnabled(false);
        primaryButton.setText("Open Microsoft Login");
        primaryButton.setEnabled(false);

        loginTask = executor.submit(() -> {
            try {
                BedrockAuthManager authManager = MsftAuthManager.loginWithDeviceCode(
                        code -> runOnUiThread(() -> showCode(code, currentGeneration)),
                        () -> !isCurrent(currentGeneration),
                        state -> runOnUiThread(() -> updateState(state, currentGeneration))
                );
                if (!isCurrent(currentGeneration)) {
                    return;
                }
                runOnUiThread(() -> {
                    if (isCurrent(currentGeneration)) {
                        statusText.setText("Signing in and saving account...");
                        codeText.setText("");
                        hintText.setText("Please wait");
                        copyButton.setEnabled(false);
                        primaryButton.setEnabled(false);
                    }
                });
                MsftAccountStore.MsftAccount account = MsftAuthManager.saveAccountAndActivateWithRetry(
                        getApplicationContext(),
                        authManager,
                        () -> !isCurrent(currentGeneration),
                        null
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
                    cancelled.set(true);
                    KsHost.emit(5, name);
                    Toast.makeText(this, "Added account: " + name, Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                });
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } catch (Exception error) {
                if (!isCurrent(currentGeneration)) {
                    return;
                }
                String message = MsftAuthManager.describeError(error);
                runOnUiThread(() -> {
                    if (!isCurrent(currentGeneration)) {
                        return;
                    }
                    failed = true;
                    deviceCode = null;
                    statusText.setText(message);
                    codeText.setText("");
                    hintText.setText("");
                    copyButton.setEnabled(false);
                    primaryButton.setText("Try Again");
                    primaryButton.setEnabled(true);
                });
            }
        });
    }

    private void showCode(MsaDeviceCode code, long currentGeneration) {
        if (!isCurrent(currentGeneration)) {
            return;
        }
        deviceCode = code;
        failed = false;
        statusText.setText("Enter this code on the Microsoft sign-in page");
        codeText.setText(code.getUserCode());
        hintText.setText(code.getVerificationUri());
        copyButton.setEnabled(true);
        primaryButton.setText("Open Microsoft Login");
        primaryButton.setEnabled(true);
    }

    private void updateState(MsftAuthManager.DeviceCodeState state, long currentGeneration) {
        if (!isCurrent(currentGeneration) || deviceCode == null) {
            return;
        }
        if (state == MsftAuthManager.DeviceCodeState.RETRYING) {
            statusText.setText("Reconnecting to Microsoft...");
        } else if (state == MsftAuthManager.DeviceCodeState.AUTHORIZED) {
            statusText.setText("Code accepted. Signing in...");
        } else {
            statusText.setText("Waiting for Microsoft sign-in...");
        }
    }

    private void openLoginPage() {
        MsaDeviceCode current = deviceCode;
        if (current == null) {
            return;
        }
        try {
            Uri uri = Uri.parse(current.getVerificationUri()).buildUpon()
                    .appendQueryParameter("otc", current.getUserCode()).build();
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(intent);
        } catch (ActivityNotFoundException | IllegalArgumentException error) {
            Toast.makeText(this, "No browser available. Open the address manually.", Toast.LENGTH_LONG).show();
        }
    }

    private void copyCode() {
        MsaDeviceCode current = deviceCode;
        if (current == null) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Microsoft sign-in code", current.getUserCode()));
        Toast.makeText(this, "Code copied", Toast.LENGTH_SHORT).show();
    }

    private boolean isCurrent(long value) {
        return value == generation.get() && !cancelled.get() && !isFinishing() && !isDestroyed();
    }

    private void cancelLogin() {
        generation.incrementAndGet();
        cancelled.set(true);
        Future<?> task = loginTask;
        loginTask = null;
        if (task != null) {
            task.cancel(true);
        }
        deviceCode = null;
    }

    @Override
    protected void onDestroy() {
        cancelLogin();
        executor.shutdownNow();
        super.onDestroy();
    }
}
