import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Signing: CI passes OPTIJD_* env vars; locally .signing/keystore.properties (gitignored) is used.
val localSigning = Properties().apply {
    rootProject.file(".signing/keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
fun signing(key: String): String? = System.getenv("OPTIJD_$key") ?: localSigning.getProperty(key)

android {
    namespace = "app.optijd"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.optijd"
        minSdk = 26
        targetSdk = 37
        versionCode = System.getenv("OPTIJD_VERSION_CODE")?.toInt() ?: 1
        versionName = System.getenv("OPTIJD_VERSION_NAME") ?: "dev"
    }

    signingConfigs {
        signing("STORE_FILE")?.let { path ->
            create("release") {
                storeFile = rootProject.file(path)
                storePassword = signing("STORE_PASSWORD")
                keyAlias = signing("KEY_ALIAS")
                keyPassword = signing("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }

    sourceSets["main"].assets.directories += "../shared/assets" // photos, letters and drawings; the iPhone app has the same files
}

dependencies {
    implementation(project(":shared"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.datetime)
    testImplementation(libs.junit)
}
