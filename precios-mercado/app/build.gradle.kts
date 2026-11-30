import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ar.precios.mercadocentral"
    compileSdk = 35

    defaultConfig {
        applicationId = "ar.precios.mercadocentral"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.6"
    }

    // Clave de firma FIJA: todas las versiones tienen que firmarse con la misma
    // para que Android las instale encima (actualizar) en vez de rechazarlas.
    // Los datos de la clave están FUERA del repo, en C:/android-tools/keys/firma.properties
    // (storeFile, storePassword, keyAlias, keyPassword). Hacer backup de esa carpeta:
    // sin la misma clave las versiones nuevas no se pueden instalar encima.
    val firma = Properties().apply {
        val f = file(System.getenv("PRECIOS_FIRMA") ?: "C:/android-tools/keys/firma.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    signingConfigs {
        create("app") {
            if (firma.isEmpty) {
                throw GradleException("Falta C:/android-tools/keys/firma.properties (ver README, 'Clave de firma')")
            }
            storeFile = file(firma.getProperty("storeFile"))
            storePassword = firma.getProperty("storePassword")
            keyAlias = firma.getProperty("keyAlias")
            keyPassword = firma.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("app")
        }
        release {
            // R8 achica el APK (de ~9 MB a ~1-2 MB) sacando código que no se usa.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("app")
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
