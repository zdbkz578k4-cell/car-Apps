plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Car screen mockups for the README (tools/mockups.sh): Paparazzi draws them on the JVM. Only with
// -Pmockups, so ordinary builds and CI don't carry it; it doesn't support the configuration cache here.
val mockups = providers.gradleProperty("mockups").isPresent
if (mockups) apply(plugin = libs.plugins.paparazzi.get().pluginId)

// Darb's light build, for phones that refuse the whole app over two of its services: see src/light.
val light = providers.gradleProperty("darb.light").isPresent

android {
    namespace = "net.prototux.aare"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Darb is an app of its own, built on AARE: the code keeps AARE's namespace (so its updates
        // merge), the phone sees another app.
        applicationId = "app.darb.car"
        // Android 7. Newer features need newer Android: notification channels and foreground-
        // service start (8), car audio by screen capture and the modern Wi-Fi join (10), Shizuku
        // capture (12); older phones fall back or go without. A one-time notice on Android 7
        // (MainActivity) lists what's limited there.
        minSdk = 24
        targetSdk = 37
        // The released version, raised in the release commit (the release workflow checks that the
        // tag matches): F-Droid builds the tag and reads it from here. versionCode is
        // major * 10000 + minor * 100 + patch. -PversionName / -PversionCode still override it.
        versionCode = 201
        versionName = "0.2.1"
        providers.gradleProperty("versionCode").orNull?.let { versionCode = it.toInt() }
        providers.gradleProperty("versionName").orNull?.let { versionName = it }
        // The check for a newer release on GitHub (UpdateChecker): off with -Paare.updateCheck=false,
        // for stores that update the app themselves (F-Droid).
        // Darb: off unless asked for, as AARE's releases aren't Darb's.
        buildConfigField("boolean", "UPDATE_CHECK", (providers.gradleProperty("aare.updateCheck").orNull == "true").toString())
        buildConfigField("boolean", "LIGHT", light.toString())
        if (light) versionNameSuffix = "-light"
    }
    if (light) for (type in listOf("debug", "release")) sourceSets[type].manifest.srcFile("src/light/AndroidManifest.xml")

    signingConfigs {
        // Release key from the environment (the release workflow's secrets). Without it the
        // release APK is unsigned: use the debug one locally.
        val keystore = providers.environmentVariable("AARE_KEYSTORE").orNull
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("AARE_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("AARE_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("AARE_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            // -Pdarb.trial: a trial APK signed with the build tools' own debug key, when no release key is given.
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug").takeIf { providers.gradleProperty("darb.trial").isPresent }
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }
    // The languages Darb is kept in. AARE's other translations stay in the source, for its updates.
    androidResources { localeFilters += listOf("ar", "en") }
    if (mockups) sourceSets["test"].kotlin.srcDir("src/mockups/java")
    testOptions {
        unitTests.isReturnDefaultValues = true
        // The library service's tests run it with the app's own manifest, strings and assets.
        unitTests.isIncludeAndroidResources = true
    }
    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/versions/**")
    }
    lint {
        // a sideloaded app: no Play Store policy checks
        disable += setOf("ProtectedPermissions", "QueryAllPackagesPermission")
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        // CI's check on every pull request (-Paare.apiCheck): only calls the oldest supported
        // Android doesn't have, which crash there and nowhere else. Everything else lint finds,
        // missing translations included, waits for the release's own lint.
        if (providers.gradleProperty("aare.apiCheck").isPresent) checkOnly += "NewApi"
    }
}

/**
 * The lists of podcasts and literature are the Adab app's own catalogue (../adab): one file for both
 * apps, copied into this one's assets by the build.
 */
abstract class CopyCatalog : DefaultTask() {
    @get:InputFile abstract val catalog: RegularFileProperty
    @get:OutputDirectory abstract val assets: DirectoryProperty

    @TaskAction fun copy() {
        catalog.get().asFile.copyTo(assets.get().file("darb/adab_catalog.json").asFile, overwrite = true)
    }
}

val copyCatalog = tasks.register<CopyCatalog>("copyAdabCatalog") {
    catalog.set(rootProject.layout.projectDirectory.file("../adab/app/src/main/assets/catalog.json"))
}
androidComponents { onVariants { it.sources.assets?.addGeneratedSourceDirectory(copyCatalog, CopyCatalog::assets) } }

dependencies {
    implementation(project(":aap"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.car.app.projected)
    implementation(libs.media3.session)
    // The car screen's own video player (local videos, Jellyfin).
    implementation(libs.media3.exoplayer)
    // Jellyfin re-encodes heavy files for the car as HLS.
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.kotlinx.coroutines.android)
    // Car audio without the screen-capture consent: through Shizuku (adb rights), or Android's
    // audio-policy interface when installed as a privileged app (tools/magisk).
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.hiddenapibypass)
    testImplementation(libs.junit)
    // vehicles.json and Jellyfin answers are parsed with the platform's org.json, which unit tests only see as a stub.
    testImplementation(libs.org.json)
    testImplementation(libs.robolectric)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
