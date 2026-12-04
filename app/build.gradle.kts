plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.moneytracker.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.moneytracker.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "2.7.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    // Optional: sign with your own keystore (e.g. the one the original app was built with) so the APK
    // installs as an update. Pass -PsignStoreFile=/path/to/debug.keystore; it is never committed.
    val signStore = (project.findProperty("signStoreFile") as String?)?.let(::file)?.takeIf { it.exists() }
    signingConfigs {
        if (signStore != null) {
            create("owner") {
                storeFile = signStore
                storePassword = project.findProperty("signStorePassword") as String? ?: "android"
                keyAlias = project.findProperty("signKeyAlias") as String? ?: "androiddebugkey"
                keyPassword = project.findProperty("signKeyPassword") as String? ?: "android"
            }
        }
    }

    // plain: no SMS or notification reading at all (default).
    // autodetect: adds bank SMS and UPI app notification detection.
    flavorDimensions += "detect"
    productFlavors {
        create("plain") {
            dimension = "detect"
            isDefault = true
            buildConfigField("boolean", "AUTO_DETECT", "false")
        }
        create("autodetect") {
            dimension = "detect"
            versionNameSuffix = "-autodetect"
            buildConfigField("boolean", "AUTO_DETECT", "true")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signed with the debug key so the optimized APK can be installed directly.
            // Replace with your own signing config before publishing to the Play Store.
            signingConfig = signingConfigs.findByName("owner") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        // Lets the migration test read the exported Room schemas (debug builds only, not the release APK).
        getByName("debug").assets.srcDir("$projectDir/schemas")
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.systemProperty("roborazzi.test.record", "true")
                // Optional: -ProbolectricRepo=<maven mirror url> if Maven Central is unreachable.
                project.findProperty("robolectricRepo")?.let {
                    test.systemProperty("robolectric.dependency.repo.url", it.toString())
                }
            }
        }
    }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    // Frosted-glass blur for the floating dock (pure UI, no network).
    implementation("dev.chrisbanes.haze:haze:1.1.1")

    val room = "2.6.1"
    implementation("androidx.room:room-runtime:$room")
    implementation("androidx.room:room-ktx:$room")
    ksp("androidx.room:room-compiler:$room")

    testImplementation("junit:junit:4.13.2")
    // Screenshot tests: render real screens on the JVM at several screen sizes.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.39.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.39.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.room:room-testing:$room")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
