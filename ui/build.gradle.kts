plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.promyth74.armax.ui"
    compileSdk = 35

    defaultConfig {
        minSdk = 30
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
}

dependencies {
    api(project(":core"))
    api(project(":economy"))
    api(project(":gameplay"))
    api(project(":network"))
    api(project(":radar"))
    api(project(":render"))
    api(project(":vision"))

    val composeBom = platform(libs.androidx.compose.bom)
    api(composeBom)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.graphics)
    api(libs.androidx.compose.ui.tooling.preview)
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.material.icons.extended)
    api(libs.androidx.compose.foundation)
    api(libs.androidx.navigation.compose)
    api(libs.androidx.lifecycle.runtime.compose)
    debugApi(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
