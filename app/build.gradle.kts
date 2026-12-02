plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "app.gestuberns"
    compileSdk = 35

    // Número de beta: lo pone GitHub Actions al compilar (BETA = número de corrida). Compilado a mano queda en 0.
    val beta = System.getenv("BETA")?.toIntOrNull() ?: 0

    defaultConfig {
        applicationId = "app.gestuberns"
        minSdk = 29
        targetSdk = 35
        versionCode = if (beta > 0) beta else 1
        versionName = if (beta > 0) "beta-$beta" else "dev"
        buildConfigField("int", "BETA", "$beta")
    }

    // Clave fija para las betas: así cada versión nueva se instala encima sin borrar tu configuración.
    signingConfigs {
        create("beta") {
            storeFile = file("beta.keystore")
            storePassword = "gestubeta"
            keyAlias = "gestu"
            keyPassword = "gestubeta"
        }
    }
    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("beta")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("beta")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    testImplementation("junit:junit:4.13.2")
}
