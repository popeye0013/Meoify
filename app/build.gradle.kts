import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.meoify.music"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.meoify.music"
        minSdk = 26
        targetSdk = 37
        versionCode = 96
        versionName = "3.8.3"
        val isPrerelease = (project.findProperty("prerelease")?.toString() ?: "false").toBoolean()
        val buildSha = (project.findProperty("nightlySha")?.toString() ?: "").trim()
        buildConfigField("boolean", "IS_PRERELEASE", isPrerelease.toString())
        buildConfigField("String", "BUILD_SHA", "\"$buildSha\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            )
        }
    }

    // Environment variables still take priority (handy on CI); local.properties
    // is the on-device fallback. Both are gitignored, so no secret is committed.
    val localSigning = Properties().apply {
        val props = rootProject.file("local.properties")
        if (props.exists()) props.inputStream().use { load(it) }
    }

        fun signingValue(env: String, property: String, fallback: String = ""): String =
        System.getenv(env)?.takeIf { it.isNotBlank() }
            ?: localSigning.getProperty(property)?.takeIf { it.isNotBlank() }
            ?: fallback

    val hasReleaseKeystore = signingValue("MEOIFY_KEYSTORE", "meoify.keystore").isNotBlank()

    signingConfigs {
        // Real release signing is optional so contributions/forks can still
        // build without the maintainer's private keystore.
        create("release") {
            val keystorePath = signingValue("MEOIFY_KEYSTORE", "meoify.keystore")
            storeFile = if (keystorePath.isBlank()) {
                file("debug.keystore")
            } else {
                rootProject.file(keystorePath)
            }
            // The restored keystore is PKCS#12 (despite the .jks extension).
            storeType = "PKCS12"
            storePassword = signingValue("MEOIFY_STORE_PASSWORD", "meoify.storePassword")
            keyAlias = signingValue("MEOIFY_KEY_ALIAS", "meoify.keyAlias", "meoify")
            keyPassword = signingValue("MEOIFY_KEY_PASSWORD", "meoify.keyPassword")
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

dependencies {
    val composeUi = "1.9.5"
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui:$composeUi")
    implementation("androidx.compose.ui:ui-graphics:$composeUi")
    implementation("androidx.compose.ui:ui-tooling-preview:$composeUi")
    implementation("androidx.compose.foundation:foundation:$composeUi")
    implementation("androidx.compose.animation:animation:$composeUi")
    implementation("androidx.compose.material3:material3:1.5.0")
    // Theme engine builds schemes with Material color utilities.
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-gif:3.3.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.3.0")

    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.8.0")
    // Needed by PlaybackService so local file:// URIs play alongside HTTP streams.
    implementation("androidx.media3:media3-datasource:1.8.0")
    implementation("androidx.media3:media3-session:1.8.0")

    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // NewPipeExtractor is patched in tools/patch-newpipe-extractor so it can
    // run on Android 8-12: upstream calls Java 11/16 APIs that only exist on
    // Android 13+ and would crash playback with NoSuchMethodError.
    implementation(files("libs/NewPipeExtractor-v0.27.1-patched.jar"))
    // NewPipeExtractor runtime dependencies (normally pulled in by its POM).
    implementation("com.github.TeamNewPipe:nanojson:e9d656ddb49a412a5a0a5d5ef20ca7ef09549996")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    implementation("com.google.protobuf:protobuf-javalite:4.36.2")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("org.mozilla:rhino-engine:1.8.1")

    debugImplementation("androidx.compose.ui:ui-tooling:$composeUi")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
}
