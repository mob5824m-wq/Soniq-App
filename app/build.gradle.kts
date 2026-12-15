plugins {
    id("com.android.application")
}

// Same tag-derived version and GitHub repo as the root build script.
val soniqVersion: String = rootProject.extra["soniqVersion"] as String
val soniqGithubRepo: String = (rootProject.extra.properties["soniqGithubRepo"] as? String) ?: ""

/** `1.2.3` -> 10203, so every release has a higher versionCode than the last. */
fun versionCodeOf(version: String): Int {
    val parts = version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0)
    return (parts[0] * 10000 + parts[1] * 100 + parts[2]).coerceAtLeast(1)
}

val releaseKeystorePath: String? = System.getenv("SONIQ_KEYSTORE_PATH")?.takeIf { file(it).isFile }
val releaseKeystorePassword: String? = System.getenv("SONIQ_KEYSTORE_PASSWORD")?.takeIf { it.isNotEmpty() }
val releaseKeyAlias: String? = System.getenv("SONIQ_KEY_ALIAS")?.takeIf { it.isNotEmpty() }
val releaseKeyPassword: String? = System.getenv("SONIQ_KEY_PASSWORD")?.takeIf { it.isNotEmpty() }
val hasReleaseKeystore: Boolean = releaseKeystorePath != null &&
    releaseKeystorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

android {
    namespace = "com.soniq.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.soniq.app"
        minSdk = 26
        targetSdk = 35
        versionCode = versionCodeOf(soniqVersion)
        versionName = soniqVersion
        resValue("string", "soniq_update_github_repo", soniqGithubRepo)
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // Sign with a persistent release key in CI when SONIQ_KEYSTORE_* is
            // configured; fall back to debug signing locally with zero checked-in binaries.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = false
    }

    lint {
        textReport = true
    }
}

dependencies {
    implementation(project(":soniq-base"))
    testImplementation("junit:junit:4.13.2")
}
