plugins {
    id("com.android.library")
}

android {
    namespace = "com.mojang.minecraftpe"
    compileSdk = 36

    defaultConfig {
        minSdk = 28
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = false
        aidl = false
        renderScript = false
    }

    useLibrary("org.apache.http.legacy")

    lint {
        abortOnError = false
    }
}

dependencies {
    api("androidx.games:games-activity:4.4.2")
    api("androidx.appcompat:appcompat:1.7.1")
    api("com.google.android.material:material:1.13.0")

    implementation("androidx.activity:activity:1.12.2")
    implementation("androidx.annotation:annotation:1.9.1")
    implementation("androidx.browser:browser:1.9.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("androidx.lifecycle:lifecycle-common:2.6.2")
    implementation("androidx.lifecycle:lifecycle-process:2.6.2")
    implementation("androidx.loader:loader:1.1.0")
    implementation("androidx.preference:preference:1.2.1")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.sqlite:sqlite-framework:2.4.0")

    implementation("org.conscrypt:conscrypt-android:2.5.3")
    implementation("com.google.code.gson:gson:2.13.2")
    implementation(platform("com.google.firebase:firebase-bom:34.14.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-iid:21.1.0")
    implementation("com.squareup.okhttp3:okhttp:5.3.2")
    implementation("org.simpleframework:simple-xml:2.7.1")
    implementation("com.madgag.spongycastle:core:1.58.0.0")
    implementation("com.madgag.spongycastle:pkix:1.54.0.0")
    implementation("com.madgag.spongycastle:prov:1.58.0.0")
    implementation("com.android.billingclient:billing:8.3.0")
    implementation("org.jetbrains:annotations:26.0.2-1")
}
