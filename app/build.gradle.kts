import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing: keystore.properties locally, or SIGNING_* environment variables on GitHub Actions.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signing(key: String, env: String): String? = keystoreProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "com.example.liquidsurf"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.enesgithub.liquidsurf"
        minSdk = 31
        targetSdk = 37
        versionCode = 28
        versionName = "2.0.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val file = signing("storeFile", "SIGNING_STORE_FILE")
        if (file != null && rootProject.file(file).exists()) {
            create("release") {
                storeFile = rootProject.file(file)
                storePassword = signing("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signing("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signing("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Sits beside the installed app instead of replacing it.
            applicationIdSuffix = ".debug"
            enableUnitTestCoverage = true
            // Opt-in (-PandroidTestCoverage): its offline instrumentation fails on BrowserScreenKt, which broke every debug
            // build (and with it GalleryShots and the instrumented tests).
            enableAndroidTestCoverage = providers.gradleProperty("androidTestCoverage").isPresent
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Falls back to the debug key when no release key is configured (e.g. a fresh clone).
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    // Unit tests see the app's resources and merged manifest (Robolectric renders the Compose screens with them).
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.play.code.scanner)
    implementation("androidx.fragment:fragment:1.8.9")
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.work)
    // Installs the baseline profile (src/main/baseline-prof.txt) on sideloaded copies too.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // Draws the QR code a device shows to be let into the password sync (reading one uses the code scanner above).
    implementation("com.google.zxing:core:3.5.3")
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")   // the real JSON classes for unit tests
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")   // Dispatchers.setMain for sync tests
    testImplementation("org.robolectric:robolectric:4.16")   // Android framework (SharedPreferences, SQLite, Uri, Xml) on the JVM for unit tests
    testImplementation("org.mockito:mockito-core:5.14.2")   // stands in for engine objects Android only builds itself (WebResourceError, HitTestResult)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)   // Compose screens rendered under Robolectric
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Unit-test coverage: Robolectric loads app classes through its own class loader, which JaCoCo skips unless told
// (AGP adds its JaCoCo agent with inclnolocationclasses=false and no option to change it).
tasks.withType<Test>().configureEach {
    doFirst {
        fun fix(arg: String) =
            if (arg.startsWith("-javaagent:") && "jacocoagent" in arg && "inclnolocationclasses=false" in arg)
                arg.replace("inclnolocationclasses=false", "inclnolocationclasses=true") + ",excludes=jdk.internal.*"
            else arg
        jvmArgs = jvmArgs.orEmpty().map(::fix)
        val providers = jvmArgumentProviders.toList()
        jvmArgumentProviders.clear()
        providers.forEach { p -> jvmArgumentProviders.add(CommandLineArgumentProvider { p.asArguments().map(::fix) }) }
    }
}