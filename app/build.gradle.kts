import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ciUnsignedReleaseProvider = providers.gradleProperty("ciUnsignedRelease").map { it == "true" }.orElse(false)
val allowDebugReleaseSigningProvider = providers.gradleProperty("allowDebugReleaseSigning").map { it == "true" }.orElse(false)

val releaseStoreFileProvider = providers.environmentVariable("RAFA_RELEASE_STORE_FILE")
val releaseStorePasswordProvider = providers.environmentVariable("RAFA_RELEASE_STORE_PASSWORD")
val releaseKeyAliasProvider = providers.environmentVariable("RAFA_RELEASE_KEY_ALIAS")
val releaseKeyPasswordProvider = providers.environmentVariable("RAFA_RELEASE_KEY_PASSWORD")

val releaseStoreFile = releaseStoreFileProvider.orNull?.trim().orEmpty()
val releaseStorePassword = releaseStorePasswordProvider.orNull.orEmpty()
val releaseKeyAlias = releaseKeyAliasProvider.orNull.orEmpty()
val releaseKeyPassword = releaseKeyPasswordProvider.orNull.orEmpty()

val resolvedStoreFile: File? = releaseStoreFile.takeIf { it.isNotEmpty() }?.let { raw ->
    val candidate = File(raw)
    if (candidate.isAbsolute) candidate else layout.projectDirectory.file(raw).asFile
}

val hasReleaseSigning =
    resolvedStoreFile != null &&
        resolvedStoreFile.exists() &&
        releaseStorePassword.isNotEmpty() &&
        releaseKeyAlias.isNotEmpty() &&
        releaseKeyPassword.isNotEmpty()

android {
    namespace = "com.rafa.audiodsp"
    compileSdk = 34

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = resolvedStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    defaultConfig {
        applicationId = "com.rafa.audiodsp"
        minSdk = 28
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ciUnsignedRelease = ciUnsignedReleaseProvider.get()
            val allowDebugReleaseSigning = allowDebugReleaseSigningProvider.get()
            signingConfig = when {
                ciUnsignedRelease -> null
                hasReleaseSigning -> signingConfigs.getByName("release")
                allowDebugReleaseSigning -> signingConfigs.getByName("debug")
                else -> null
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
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

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
