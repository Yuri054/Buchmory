plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Set by CI from repository secrets; absent in local builds.
val sharedKeystore: String? = System.getenv("BUCHMORY_KEYSTORE")

android {
    namespace = "com.buchmory.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.buchmory.app"
        minSdk = 26
        targetSdk = 35
        // CI passes the run number so every build counts upwards.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = System.getenv("BUCHMORY_VERSION")?.takeIf { it.isNotBlank() } ?: "1.0-dev"
    }

    signingConfigs {
        if (sharedKeystore != null) {
            create("shared") {
                storeFile = file(sharedKeystore)
                storePassword = System.getenv("BUCHMORY_KEYSTORE_PASSWORD")
                keyAlias = "buchmory"
                keyPassword = System.getenv("BUCHMORY_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Release builds are compiled ahead of time, shrunk by R8 and use
            // Compose's baseline profiles, so they scroll far more smoothly
            // than debug builds.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // A fixed key lets each new build update the previous install.
            // Without it, fall back to the (per-machine) debug key.
            signingConfig = signingConfigs.getByName(if (sharedKeystore != null) "shared" else "debug")
        }
    }
    lint {
        checkReleaseBuilds = false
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
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.coil.compose)
    implementation(libs.play.services.code.scanner)
    // Text recognition through Google Play services: the model lives there, not in the APK.
    implementation(libs.play.services.text.recognition)
    debugImplementation(libs.androidx.ui.tooling)

    testImplementation(libs.junit)
    // Android's built-in org.json is a stub in local unit tests.
    testImplementation(libs.org.json)
}
