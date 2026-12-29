import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val keystoreProperties = Properties().apply {
    val text = providers.fileContents(
        rootProject.layout.projectDirectory.file("keystore.properties")
    ).asText.orNull
    if (!text.isNullOrBlank()) load(text.reader())
}

fun signingValue(envName: String, propertyName: String): String? =
    providers.environmentVariable(envName).orNull?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("KONSTBAKGRUND_KEYSTORE", "storeFile")?.let { rootProject.file(it) }
val releaseStorePassword = signingValue("KONSTBAKGRUND_KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("KONSTBAKGRUND_KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("KONSTBAKGRUND_KEY_PASSWORD", "keyPassword")

android {
    namespace = "com.example.konstbakgrund"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.konstbakgrund"
        minSdk = 24
        targetSdk = 37
        versionCode = 10
        versionName = "0.3.0-beta08"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseStoreFile != null && releaseStoreFile.isFile &&
            releaseStorePassword != null && releaseKeyAlias != null && releaseKeyPassword != null
        ) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    buildTypes {
        release {
            // Faller tillbaka på den lokala debug-nyckeln så att beta-APK:er kan uppdatera
            // en befintlig installation. Ange egen nyckel via keystore.properties eller
            // KONSTBAKGRUND_*-miljövariabler för en fast release-signering.
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
            optimization {
                enable = true
                // Begränsa inte packageScope till enskilda paket: då kan R8 göra
                // Kotlin-standardbibliotekets klasser otillgängliga (IllegalAccessError).
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}