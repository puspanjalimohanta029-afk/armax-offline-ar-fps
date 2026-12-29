plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.promyth74.armax.gameplay"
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

    lint {
        disable += "NullSafeMutableLiveData"
    }
}

dependencies {
    api(project(":core"))
    api(project(":economy"))
    api(project(":network"))
    api(project(":radar"))
    api(project(":render"))
    api(project(":vision"))
    testImplementation(libs.junit)
}
