import java.util.Properties

plugins {
    id("com.android.application")
}

val repoRoot = rootProject.projectDir.parentFile
val keystorePropertiesFile = File(repoRoot, "release/key.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.ks.android.minecrft.launcher"
    compileSdk = 36
    ndkVersion = "30.0.16248370"

    defaultConfig {
        applicationId = "com.ks.android.minecrft.launcher"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                cppFlags += "-O2"
            }
        }
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.isFile) {
                storeFile = File(repoRoot, "release/" + keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = false
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDir(layout.buildDirectory.dir("generated/jniLibs"))
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.31.5"
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
            // libgxcore.so carries an appended runtime ZIP; never strip or
            // rewrite the bundled runtime libraries.
            keepDebugSymbols += setOf(
                "**/libgxcore.so",
                "**/libPlayFabMultiplayer.so",
                "**/libHttpClient.Android.so",
                "**/libdiscord_partner_sdk.so",
            )
        }
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/INDEX.LIST",
            )
        }
    }
}

dependencies {
    implementation(project(":minecraft-compat"))
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    // Minecraft 1.26.30+ Realms/online services reference Play Games v2
    // classes from native code. Upstream LeviLauncher added this dependency
    // to fix Realms hanging/not connecting (commit e698ee5 / bcecd34).
    implementation("com.google.android.gms:play-services-games-v2:21.0.0")
    implementation("com.google.code.gson:gson:2.15.0")
    implementation("net.lenni0451.commons:httpclient:1.9.2")
    implementation("net.lenni0451.commons:gson:1.9.2")
    implementation("com.github.RaphiMC:MinecraftAuth:main-SNAPSHOT")
}

val cargoBuild = tasks.register<Exec>("cargoBuild") {
    workingDir = repoRoot
    commandLine("cargo", "build", "--release", "--target", "aarch64-linux-android")
    environment("CARGO_TARGET_DIR", repoRoot.resolve("target").absolutePath)
}

val copyRustLib = tasks.register<Copy>("copyRustLib") {
    dependsOn(cargoBuild)
    val ndkVersionValue = "30.0.16248370"
    val sdkDir = System.getenv("ANDROID_HOME")
        ?: System.getenv("ANDROID_SDK_ROOT")
        ?: android.sdkDirectory.absolutePath
    val ndkLibCxxShared = File(
        sdkDir,
        "ndk/$ndkVersionValue/toolchains/llvm/prebuilt/linux-x86_64/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so",
    )
    from(repoRoot.resolve("target/aarch64-linux-android/release/libks_mcl.so"))
    from(ndkLibCxxShared) {
        onlyIf { ndkLibCxxShared.isFile }
    }
    into(layout.buildDirectory.dir("generated/jniLibs/arm64-v8a"))
}

tasks.named("preBuild") {
    dependsOn(copyRustLib)
}
