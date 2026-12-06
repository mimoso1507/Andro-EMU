import java.time.LocalDate
import java.time.ZoneId

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// El manual (tools/andro-emu-manual.html) va dentro de la APK como assets/manual.html,
// así se abre sin internet desde Ajustes › Acerca de.
val manualAssets = layout.buildDirectory.dir("generated/manual-assets")
val copyManual by tasks.registering(Copy::class) {
    from(rootProject.file("tools/andro-emu-manual.html"))
    into(manualAssets)
    rename { "manual.html" }
}
tasks.named("preBuild") { dependsOn(copyManual) }

android {
    namespace = "com.androemu.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.androemu.launcher"
        minSdk = 26
        targetSdk = 35
        // En GitHub Actions cada compilación lleva su número (GITHUB_RUN_NUMBER) y la fecha,
        // para que en Ajustes › Acerca de y en Android se vea qué APK está instalada.
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        val sha = System.getenv("GITHUB_SHA")?.take(7)
        val fecha = LocalDate.now(ZoneId.of("America/Costa_Rica")).toString()
        versionCode = run ?: 1
        versionName = if (run != null) "0.2.$run ($fecha${sha?.let { " · $it" } ?: ""})" else "0.2.0-local"
    }

    // Firma fija: si GitHub Actions tiene los secretos ANDROEMU_KEYSTORE_B64 y
    // ANDROEMU_KEYSTORE_PASSWORD, el flujo escribe app/androemu.keystore y todas las APK salen
    // con la misma clave, así Android deja instalar encima sin desinstalar. Sin secretos se usa
    // la clave debug (que GitHub genera nueva en cada compilación).
    val fixedKey = file("androemu.keystore")
    val fixedPass = System.getenv("ANDROEMU_KEYSTORE_PASSWORD")
    val useFixed = fixedKey.isFile && !fixedPass.isNullOrEmpty()
    if (useFixed) {
        signingConfigs {
            create("androemu") {
                storeFile = fixedKey
                storePassword = fixedPass
                keyAlias = "androemu"
                keyPassword = fixedPass
            }
        }
    }

    buildTypes {
        debug {
            if (useFixed) signingConfig = signingConfigs.getByName("androemu")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (useFixed) "androemu" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    sourceSets["main"].assets.srcDir(manualAssets.get().asFile)
    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.media3:media3-exoplayer:1.5.0")
    implementation("androidx.media3:media3-ui:1.5.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
