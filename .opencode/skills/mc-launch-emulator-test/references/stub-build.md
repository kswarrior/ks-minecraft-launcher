# Local "Minecraft" test stub — build reference

A minimal, clearly-labelled stub that mimics a real game package so KS MPL's runtime detection, diagnostics, and reliable launch can be exercised without the real Minecraft APK. **Test-only; never commit or bundle.** Keep it under `/tmp/opencode/mcstub_rich/`.

## Layout
```
/tmp/opencode/mcstub_rich/
  AndroidManifest.xml
  src/com/mojang/minecraftpe/GameApplication.java
  src/com/mojang/minecraftpe/MainActivity.java
  res/layout/game_main.xml
  res/values/{strings,themes}.xml
  jni/gametest.c            # tiny JNI lib returning "NATIVE-HELLO"
  lib/x86_64/libgametest.so # compiled by NDK
```

## AndroidManifest.xml
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="com.mojang.minecraftpe">
    <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35" />
    <application
        android:name=".GameApplication"
        android:label="Minecraft Test Stub"
        android:theme="@style/GameTheme">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:screenOrientation="sensorLandscape">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

## GameApplication.java
```java
package com.mojang.minecraftpe;
import android.app.Application;
import android.util.Log;
public final class GameApplication extends Application {
    public static final String TAG = "MinecraftRichStub";
    public static volatile boolean created;
    @Override public void onCreate() {
        super.onCreate();
        created = true;
        Log.i(TAG, "GameApplication.onCreate pkg=" + getPackageName()
                + " res=" + getResources().getString(R.string.game_hello));
    }
}
```

## MainActivity.java
```java
package com.mojang.minecraftpe;
import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
public final class MainActivity extends Activity {
    public static final String TAG = "MinecraftRichStub";
    static { System.loadLibrary("gametest"); }
    private native String nativeHello();
    private int clicks;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Log.i(TAG, "onCreate appIsGame=" + (getApplication() instanceof GameApplication)
                + " res=" + getResources().getString(R.string.game_hello)
                + " classLoader=" + getClassLoader().getClass().getName()
                + " native=" + nativeHello());
        setContentView(R.layout.game_main);
        final TextView tv = findViewById(R.id.game_text);
        Button btn = findViewById(R.id.game_button);
        btn.setOnClickListener(v -> {
            clicks++;
            tv.setText(getString(R.string.game_hello) + " " + nativeHello() + " CLICK-" + clicks);
            Log.i(TAG, "button clicked " + clicks);
        });
    }
    @Override protected void onStart() { super.onStart(); Log.i(TAG, "onStart"); }
    @Override protected void onResume() { super.onResume(); Log.i(TAG, "onResume"); }
    @Override protected void onPause() { Log.i(TAG, "onPause"); super.onPause(); }
    @Override protected void onStop() { Log.i(TAG, "onStop"); super.onStop(); }
    @Override protected void onDestroy() { Log.i(TAG, "onDestroy"); super.onDestroy(); }
    @Override public void onBackPressed() { Log.i(TAG, "onBackPressed"); finish(); }
}
```

## res/layout/game_main.xml
```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent" android:layout_height="match_parent"
    android:gravity="center" android:orientation="vertical" android:background="#10231E">
    <TextView android:id="@+id/game_text" android:layout_width="wrap_content"
        android:layout_height="wrap_content" android:textColor="#F2FBF7" android:textSize="24sp"
        android:text="@string/game_hello" />
    <Button android:id="@+id/game_button" android:layout_width="wrap_content"
        android:layout_height="wrap_content" android:layout_marginTop="24dp"
        android:text="@string/game_button" />
</LinearLayout>
```

## res/values/strings.xml + themes.xml
```xml
<!-- strings.xml -->
<resources>
    <string name="game_hello">GAME-RESOURCE-HELLO</string>
    <string name="game_button">GAME-BUTTON</string>
</resources>
<!-- themes.xml -->
<resources>
    <style name="GameTheme" parent="@android:style/Theme.Material.NoActionBar">
        <item name="android:windowBackground">#10231E</item>
    </style>
</resources>
```

## jni/gametest.c
```c
#include <jni.h>
JNIEXPORT jstring JNICALL Java_com_mojang_minecraftpe_MainActivity_nativeHello(
        JNIEnv* env, jobject thiz) {
    return (*env)->NewStringUTF(env, "NATIVE-HELLO");
}
```

## Build commands
```bash
set -e
cd /tmp/opencode/mcstub_rich
NDK=/usr/local/lib/android/sdk/ndk/27.3.13750724
AAPT2=/usr/local/lib/android/sdk/build-tools/36.0.0/aapt2
BT=/usr/local/lib/android/sdk/build-tools/36.0.0
AJ=/usr/local/lib/android/sdk/platforms/android-36/android.jar

# 1. native lib
mkdir -p jni lib/x86_64
$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/x86_64-linux-android26-clang \
  -shared -fPIC -Ijni -o lib/x86_64/libgametest.so jni/gametest.c

# 2. resources + R.java
$AAPT2 link -o base.apk -I "$AJ" --manifest AndroidManifest.xml -R compiled_res.zip --auto-add-overlay --java gen
# (compile res first with $AAPT2 compile res --compiled_res.zip if needed)

# 3. dex
rm -rf classes dex && mkdir -p classes dex
javac --release 8 -classpath "$AJ" -d classes gen/com/mojang/minecraftpe/R.java src/com/mojang/minecraftpe/*.java
$BT/d8 --lib "$AJ" --output dex $(find classes -name '*.class')

# 4. assemble + sign
cp base.apk unsigned.apk
(cd dex && zip -q ../unsigned.apk classes.dex)
zip -q -r unsigned.apk lib
$BT/zipalign -f 4 unsigned.apk aligned.apk
$BT/apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android \
  --key-pass pass:android --ks-key-alias androiddebugkey --out rich.apk aligned.apk

# 5. install
adb install -r rich.apk
```

> Note: adapt the NDK path/version and the `aapt2 compile` step to the SDK present on the machine. The stub only needs to exist to exercise KS MPL's host; it is not Minecraft.