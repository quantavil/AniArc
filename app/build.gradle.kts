import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
}

val localProperties =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) {
            file.inputStream().use(::load)
        }
    }

val malClientId: String =
    listOfNotNull(
        localProperties.getProperty("MAL_CLIENT_ID"),
        providers.environmentVariable("MAL_CLIENT_ID").orNull,
    ).firstOrNull { it.isNotBlank() }
        .orEmpty()
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

val releaseStoreFile: String? =
    listOfNotNull(
        localProperties.getProperty("RELEASE_STORE_FILE"),
        providers.environmentVariable("RELEASE_STORE_FILE").orNull,
    ).firstOrNull { it.isNotBlank() }

val releaseStorePassword: String? =
    listOfNotNull(
        localProperties.getProperty("RELEASE_STORE_PASSWORD"),
        providers.environmentVariable("RELEASE_STORE_PASSWORD").orNull,
    ).firstOrNull { it.isNotBlank() }

val releaseKeyAlias: String? =
    listOfNotNull(
        localProperties.getProperty("RELEASE_KEY_ALIAS"),
        providers.environmentVariable("RELEASE_KEY_ALIAS").orNull,
    ).firstOrNull { it.isNotBlank() }

val releaseKeyPassword: String? =
    listOfNotNull(
        localProperties.getProperty("RELEASE_KEY_PASSWORD"),
        providers.environmentVariable("RELEASE_KEY_PASSWORD").orNull,
    ).firstOrNull { it.isNotBlank() }

val hasReleaseSigning: Boolean =
    !releaseStoreFile.isNullOrBlank() &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank() &&
        file(releaseStoreFile).exists()

android {
    namespace = "com.quantavil.aniarc"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.quantavil.aniarc"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("String", "MAL_CLIENT_ID", "\"$malClientId\"")
        buildConfigField("String", "MAL_REDIRECT_URI", "\"aniarc://auth/callback\"")
        buildConfigField("String", "GITHUB_REPO", "\"quantavil/AniArc\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(checkNotNull(releaseStoreFile))
                storePassword = checkNotNull(releaseStorePassword)
                keyAlias = checkNotNull(releaseKeyAlias)
                keyPassword = checkNotNull(releaseKeyPassword)
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
            }
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "src/release/keepRules/aniarc.keep",
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        screenshotTests.create("screenshotTest") {
            engineVersion = libs.versions.screenshotValidation.get()
            targetVariants.add("debug")
            dependencies {
                implementation(libs.androidx.compose.ui.tooling)
                implementation(libs.screenshot.validation.api)
            }
        }
    }

    ksp {
        arg("room.schemaLocation", "$projectDir/schemas")
    }

    sourceSets {
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/**/LICENSE.txt"
            excludes += "META-INF/**/*.version"
            excludes += "META-INF/**/*.md"
            excludes += "META-INF/**/*.properties"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.windowsizeclass)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.navigation3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.material)

    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.work)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.client.auth)
    debugImplementation(libs.ktor.client.logging)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)

    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.google.tink.android)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.browser)
    implementation(libs.jsoup)
    implementation(libs.cache4k)
    implementation(libs.reorderable)
    implementation(libs.telephoto.zoomable.image.coil3)
    implementation(libs.telephoto.flick)
    implementation(libs.timber)
    lintChecks(libs.compose.lint.checks)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.leakcanary.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.turbine)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.work.testing)
}

val syncScreenshots =
    tasks.register<Copy>("syncScreenshots") {
        group = "verification"
        description = "Copies rendered Compose screenshot baselines into root screenshots/ for easy review and annotation."
        from(layout.projectDirectory.dir("src/screenshotTestDefaultDebug/reference")) {
            include("**/*.png")
            eachFile {
                val hashSuffix = Regex("_[0-9a-f]{8}_\\d+\\.png$")
                val cleaned = name.replace(hashSuffix, ".png")
                val friendly = Regex("^[^_]+Preview_(.+)$").matchEntire(cleaned)?.groupValues?.get(1) ?: cleaned
                path = friendly
            }
            includeEmptyDirs = false
        }
        into(rootProject.layout.projectDirectory.dir("screenshots"))
    }

tasks.matching { it.name == "updateDebugScreenshotTestDefaultTestSuite" }.configureEach {
    finalizedBy(syncScreenshots)
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint().editorConfigOverride(
            mapOf(
                "ktlint_standard_function-naming" to "disabled",
                "ktlint_standard_max-line-length" to "140",
                "ktlint_standard_no-wildcard-imports" to "disabled",
                "ktlint_standard_trailing-comma-on-call-site" to "enabled",
                "ktlint_standard_trailing-comma-on-declaration-site" to "enabled",
                "ktlint_standard_filename" to "disabled",
                "ktlint_standard_backing-property-naming" to "disabled",
            ),
        )
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.kts")
        ktlint()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

detekt {
    toolVersion = libs.versions.detekt.get()
    buildUponDefaultConfig = true
    allRules = false
    config.setFrom(files(rootProject.file("config/detekt/detekt.yml")))
    baseline.set(file("detekt-baseline.xml"))
    source.setFrom(
        files(
            "src/main/java",
            "src/debug/java",
            "src/release/java",
            "src/test/java",
            "src/androidTest/java",
            "src/screenshotTest/kotlin",
        ),
    )
}
