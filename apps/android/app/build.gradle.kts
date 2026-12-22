plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.digitronics.simplecalc"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        // Never change this: Android would treat the app as a different one.
        applicationId = "app.digitronics.simplecalc"
        minSdk = 26
        targetSdk = 36
        // Must go up with every release that is installed on a phone.
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Left unsigned here: sign.sh signs it with the key kept in MyVault.
        }
    }

    buildFeatures.compose = true
    dependenciesInfo.includeInApk = false
    lint.warningsAsErrors = true
    lint.disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "NewerVersionAvailable", "OldTargetApi")
    // The app stores nothing, so there is no data to write backup rules for.
    lint.disable += "DataExtractionRules"

    testOptions.unitTests {
        isIncludeAndroidResources = true
        all { it.systemProperty("simplecalc.cases", rootDir.resolve("../../test/shared/calculator-cases.tsv").path) }
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
