import java.net.HttpURLConnection
import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.perfecta.badiya.android"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.perfecta.badiya"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        // The static pack catalog (no API server in the MVP). Override with -Pbadiya.catalogUrl=...
        val catalogUrl = providers.gradleProperty("badiya.catalogUrl")
            .getOrElse("https://github.com/GhiathMutlak/badiya/releases/download/catalog/catalog.json")
        buildConfigField("String", "CATALOG_URL", "\"$catalogUrl\"")
        // Pro stays off until a legal payment route exists (APP-05).
        buildConfigField("boolean", "PRO_ENABLED", "false")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    androidResources {
        // PBF glyphs and PMTiles are already compressed.
        noCompress += listOf("pbf", "pmtiles")
        localeFilters += listOf("ar", "en")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":shared:sdk"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.service)
    implementation(libs.navigation.compose)
    implementation(libs.core.ktx)
    implementation(libs.splashscreen)
    implementation(libs.work.runtime)
    implementation(libs.play.location)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play.services)
    implementation(libs.maplibre)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.okhttp)
    implementation(libs.serialization.json)
    implementation(libs.datetime)
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

/**
 * The overview map (zoom 0-8, the whole Gulf and Levant) ships inside the APK so the map is
 * never empty. The pack pipeline publishes it next to catalog.json; this task fetches it once.
 * Without a connection, or before the first publish, the APK is built without it and the map
 * shows region packs only. Override with -Pbadiya.overviewUrl=... (an empty value skips it).
 */
abstract class FetchOverviewMap : DefaultTask() {
    @get:Input abstract val url: Property<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction fun fetch() {
        val dir = outputDir.get().asFile.apply { mkdirs() }
        val target = File(dir, "overview.pmtiles")
        if (url.get().isBlank()) { target.delete(); return }
        val tmp = File(dir, "overview.part")
        try {
            val conn = URI(url.get()).toURL().openConnection() as HttpURLConnection
            conn.connectTimeout = 30_000; conn.readTimeout = 120_000; conn.instanceFollowRedirects = true
            if (conn.responseCode != 200) { logger.warn("Overview map not available (${conn.responseCode}); building without it."); return }
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it, 1 shl 16) } }
            check(tmp.length() > 1024) { "overview map download is too small" }
            tmp.renameTo(target)
            logger.lifecycle("Overview map: ${target.length() / 1_000_000} MB")
        } catch (e: Exception) {
            tmp.delete()
            logger.warn("Overview map not downloaded (${e.message}); building without it.")
        }
    }
}

val fetchOverviewMap = tasks.register<FetchOverviewMap>("fetchOverviewMap") {
    url.set(providers.gradleProperty("badiya.overviewUrl")
        .orElse("https://github.com/GhiathMutlak/badiya/releases/download/catalog/overview.pmtiles"))
    outputDir.set(layout.buildDirectory.dir("generated/overview"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(fetchOverviewMap, FetchOverviewMap::outputDir)
    }
}
