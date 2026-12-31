import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Everything Android and iPhone share: the planner, the languages and all the screens. What a phone does its own way (files, sound,
 * alarms) is in androidMain and :app for Android, and in iosMain and iosApp/ for iPhone.
 */
kotlin {
    android {
        namespace = "app.optijd.shared"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        minSdk = 26
        compilerOptions { jvmTarget = JvmTarget.JVM_17 }
    }
    // Not an app: runs the tests, and draws the screens the way an iPhone does (the same Skia) on a computer without Xcode.
    jvm { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "Shared"
            isStatic = true
            binaryOption("bundleId", "app.optijd.shared")
        }
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("java") { withJvm(); withCompilations { it.target.name == "android" } } // files, dates and gzip of Java
            group("skiko") { withJvm(); group("ios") { withIos() } } // drawing with Skia
        }
    }
    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.lifecycle.compose)
            implementation(libs.coroutines.core)
            implementation(libs.datetime)
            implementation(libs.serialization.json)
        }
        androidMain.dependencies { implementation(libs.activity.compose) }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.compose.ui.test)
            implementation(libs.junit)
        }
    }
}

tasks.withType<Test>().configureEach {
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 4).coerceIn(1, 4)
    // The walks through the app as an iPhone draws it (WalkTest.kt): on GitHub real iPhones do that, and it would only hold up a release.
    if (System.getenv("CI") != null) filter { excludeTestsMatching("*WalkIPhone*"); excludeTestsMatching("*WalkBike*"); excludeTestsMatching("*LooksLight*"); excludeTestsMatching("*LooksDark*") }
}
