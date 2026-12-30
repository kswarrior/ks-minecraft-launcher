package com.ks.android.minecrft.launcher;

import android.app.Application;

/**
 * Application host for the launcher and the Minecraft game activity.
 *
 * Per-version storage and assets are redirected only by GameHostActivity, the
 * same way LeviLauncher isolates Minecraft. Helper activities (Xbox/XAL
 * browser authentication, Firebase, WebView, and other AndroidX components)
 * keep the normal application Context and storage paths.
 */
public class KsApplication extends Application {
    private static volatile KsApplication appContext;

    @Override
    public void onCreate() {
        super.onCreate();
        appContext = this;
    }

    public static KsApplication getAppContext() {
        return appContext;
    }
}
