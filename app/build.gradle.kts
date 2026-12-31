plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val armaxKeystorePath: String? = System.getenv("ARMAX_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
    ?: System.getenv("RELEASE_STORE_FILE")?.takeIf { it.isNotBlank() }
val armaxStorePassword: String? = System.getenv("ARMAX_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: System.getenv("RELEASE_STORE_PASSWORD")?.takeIf { it.isNotBlank() }
val armaxKeyAlias: String? = System.getenv("ARMAX_KEY_ALIAS")?.takeIf { it.isNotBlank() }
    ?: System.getenv("RELEASE_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val armaxKeyPassword: String? = System.getenv("ARMAX_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: System.getenv("RELEASE_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
val hasReleaseSigning: Boolean = armaxKeystorePath != null &&
    file(armaxKeystorePath).exists() &&
    armaxStorePassword != null &&
    armaxKeyAlias != null &&
    armaxKeyPassword != null

android {
    namespace = "com.promyth74.armax"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.promyth74.armax"
        minSdk = 30
        targetSdk = 35
        versionCode = 11
        versionName = "1.6.0"

        // Universal 64-bit + 32-bit compatibility (iQOO Z10x API 35 & OPPO F11 API 30)
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(armaxKeystorePath!!)
                storePassword = armaxStorePassword
                keyAlias = armaxKeyAlias
                keyPassword = armaxKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    applicationVariants.all {
        if (buildType.name == "release") {
            val verName = versionName
            outputs.all {
                (this as? com.android.build.gradle.internal.api.BaseVariantOutputImpl)?.outputFileName =
                    "Armax-v${verName}-release.apk"
            }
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
        buildConfig = true
    }

    lint {
        disable += listOf(
            "NullSafeMutableLiveData",
            "RememberInComposition",
            "FrequentlyChangingValue",
            "AutoboxingStateCreation",
            "AutoboxingStateValueProperty",
            "CoroutineCreationDuringComposition",
            "FlowOperatorInvokedInComposition",
            "MutableCollectionMutableState",
            "OpaqueUnitKey",
            "ProduceStateDoesNotAssignValue",
            "UnrememberedMutableState",
            "UnrememberedMutableInteractionSource",
        )
    }

    // Keep ML models, 3D glb/gltf assets, native .so, and SoundPool/BGM audio uncompressed for fast mmap / 16 KB alignment.
    androidResources {
        noCompress += listOf("task", "tflite", "glb", "gltf", "so", "wav", "ogg", "mp3")
    }

    // Android 15 (iQOO Z10x): 16 KB memory page alignment for native .so libraries.
    packaging {
        jniLibs {
            useLegacyPackaging = false
            pickFirsts += listOf("lib/**/libc++_shared.so")
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":vision"))
    implementation(project(":render"))
    implementation(project(":network"))
    implementation(project(":radar"))
    implementation(project(":gameplay"))
    implementation(project(":economy"))
    implementation(project(":ui"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
}

val printModelAssetManifest by tasks.registering {
    group = "verification"
    description = "Prints every discovered .glb 3D model path under app/src/main/assets/models/"
    doLast {
        val modelsDir = file("src/main/assets/models")
        val glbs = modelsDir.walkTopDown()
            .filter { it.isFile && it.extension.equals("glb", ignoreCase = true) }
            .map { it.relativeTo(file("src/main/assets")).path.replace('\\', '/') }
            .sorted()
            .toList()
        logger.lifecycle("=== ARMAX 3D GLB ASSET MANIFEST (${glbs.size} files) ===")
        glbs.forEach { logger.lifecycle("  [GLB] $it") }
        if (glbs.isEmpty()) {
            throw GradleException("CRITICAL: No .glb models found under ${modelsDir.absolutePath}")
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(printModelAssetManifest)
}

