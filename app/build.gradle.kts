plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val googleServicesConfig = layout.projectDirectory.file("google-services.json")
val hasFirebaseConfig = googleServicesConfig.asFile.exists()
if (hasFirebaseConfig) {
    apply(plugin = "com.google.gms.google-services")
}

// The bundled vehicle-reference dataset is a mirror of the root
// `vehicle-reference/` directory. A Sync task keeps the copy exact (stale
// asset files are removed), so a fresh build never needs manual file copying.
val vehicleReferenceRoot = rootProject.layout.projectDirectory.dir("vehicle-reference")
val vehicleReferenceAssets = layout.projectDirectory.dir("src/main/assets/vehicle-reference")

val syncVehicleReferenceAssets by tasks.registering(Sync::class) {
    group = "build"
    description =
        "Mirrors the root vehicle-reference dataset into app assets before asset merging."
    from(vehicleReferenceRoot)
    into(vehicleReferenceAssets)
    // Never wipe the bundled dataset if the root directory is unavailable.
    onlyIf { file(vehicleReferenceRoot.dir("manifest.json")).exists() }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(syncVehicleReferenceAssets)
}

// Signing is opt-in and environment-driven. Without all four variables the
// release variant remains unsigned; CI then publishes a clearly labelled
// debug development build instead of pretending it is signed.
val releaseKeystorePath = providers.environmentVariable("FLEETPULSE_KEYSTORE_FILE").orNull
val releaseKeystorePassword = providers.environmentVariable("FLEETPULSE_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("FLEETPULSE_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("FLEETPULSE_KEY_PASSWORD").orNull
val hasReleaseSigning = listOf(
    releaseKeystorePath,
    releaseKeystorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { !it.isNullOrBlank() } && file(releaseKeystorePath!!).exists()

android {
    namespace = "com.fleetpulse.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.fleetpulse.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 28
        versionName = "5.15.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
        // True only when app/google-services.json is present at build time. The
        // optional account UI stays safe and fully guest-capable otherwise.
        buildConfigField("boolean", "FIREBASE_CONFIGURED", hasFirebaseConfig.toString())
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    sourceSets {
        // Room exports schemas for migration tests; androidTest reads them
        // from assets so MigrationTestHelper can open an older version.
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")
    implementation("com.google.zxing:core:3.5.3")

    // Optional account foundation (Release 1). Release operation is gated on
    // app/google-services.json; without it the app stays guest-only.
    val firebaseBom = platform("com.google.firebase:firebase-bom:33.16.0")
    implementation(firebaseBom)
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
