import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Release signing material, loaded from a file outside the project.
 *
 * Kept out of the build script so the passwords are not sitting in a file that gets copied around, and read
 * defensively so a machine without the keystore can still build debug. Android identifies an app by its
 * signature: this exact key is the only thing that can update an installed HomeCam in place, and without it the
 * only path is uninstall-and-reinstall, which wipes the viewer's camera names, zones and PIN.
 */
val signingProps = Properties().apply {
    val file = rootProject.file("../signing/keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val hasSigning = signingProps.getProperty("storeFile")?.let { File(it).exists() } == true

android {
    namespace = "com.octopols.homecam"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.octopols.homecam"
        // 23 rather than 21: libVLC's shared objects need it, and no Android TV device ships below it.
        minSdk = 23
        targetSdk = 34
        versionCode = 2
        versionName = "1.0.1"
    }

    signingConfigs {
        if (hasSigning) {
            create("release") {
                storeFile = File(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
                // Both signature schemes: v2 is what modern Android verifies, v1 is what lets a sideloaded
                // APK install on the older end of the range this app supports.
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // Suffixed so a debug build can sit alongside a release one on the same TV — useful when
            // comparing a change against what is already on the wall.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Left off on purpose. R8 strips libVLC's JNI entry points unless they are kept explicitly, and
            // the failure is a runtime crash inside native code rather than a build error — which is a poor
            // thing to discover on a wall-mounted TV. The APK is larger; correctness is worth more here.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )

            if (hasSigning) signingConfig = signingConfigs.getByName("release")

            // The real performance win, and the reason a release build is worth making for daily use: a debug
            // build leaves Compose's runtime checks and source information in place, and disables ART's ahead-of
            // -time optimisation because the app is debuggable. Turning that off is worth far more here than any
            // amount of code shrinking, and costs nothing in correctness.
            isDebuggable = false
            isJniDebuggable = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // Needed by the About screen, which reads VERSION_NAME and VERSION_CODE. Off by default since
        // AGP 8.0, so it has to be asked for.
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }

        jniLibs {
            // libVLC ships large .so files per ABI. Leaving them uncompressed lets the platform mmap them
            // straight out of the APK instead of unpacking to internal storage on install — faster first
            // launch, and it does not double the space used on a TV box with little of it.
            useLegacyPackaging = false
        }
    }

    // libVLC ships a full decoder stack per ABI, so a single APK carrying every ABI measures ~198 MB —
    // roughly 40-55 MB of that is the one architecture the target device can actually use, and the rest is
    // dead weight it still has to download and store. On a TV box with limited internal storage that is the
    // difference between "sideload it" and "can't".
    //
    // Splitting produces one APK per ABI instead. arm64-v8a is what modern TV hardware runs, armeabi-v7a
    // covers older boxes, and x86_64 keeps the Android TV emulator usable — dropping that one would mean the
    // app could not be run at all without physical hardware on the desk. 32-bit x86 is omitted; no current
    // emulator image or device needs it.
    //
    // No universal APK: it would be the 198 MB artefact this exists to avoid, and having it sitting in the
    // output directory is how it ends up being the one someone installs.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)

    implementation(libs.tv.material)
    implementation(libs.coroutines.android)
    implementation(libs.libvlc)

    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
}
