plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.pdxzone.test_osmdroid_lostrat"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pdxzone.test_osmdroid_lostrat"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.useJUnitPlatform()
            }
        }
    }
}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("net.jqwik:jqwik:1.10.1")
    testImplementation("org.junit.vintage:junit-vintage-engine:6.1.1")
    testImplementation("org.junit.platform:junit-platform-launcher:6.1.1")
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)

    // 7.0.2-lostrat-SNAPSHOT from mavenlocal (adds MapsForgeTileCacheKeys and the
    // MapsForgeTileProvider cache reader/writer pairing fix, 2026-08-01)
    implementation("com.github.lostrat:osmdroid-android:7.0.2-lostrat-SNAPSHOT")
    implementation("com.github.lostrat:osmdroid-mapsforge:7.0.2-lostrat-SNAPSHOT")
    implementation("com.github.lostrat:osmdroid-geopackage:7.0.2-lostrat-SNAPSHOT")

    // previous tagged release from mavenlocal
    // implementation("com.github.lostrat:osmdroid-android:7.0.1-lostrat")
    // implementation("com.github.lostrat:osmdroid-mapsforge:7.0.1-lostrat")
    // implementation("com.github.lostrat:osmdroid-geopackage:7.0.1-lostrat")

    // implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-android:v7.0.0-lostrat")
    // implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-mapsforge:v7.0.0-lostrat")
    // implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-geopackage:v7.0.0-lostrat")

// these are the latest master-SNAPSHOT versions
//   implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-android:master-SNAPSHOT")
//   implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-mapsforge:master-SNAPSHOT")
//   implementation("com.github.LostRat.osmdroid-lostrat:osmdroid-geopackage:master-SNAPSHOT")

//    implementation ("org.mapsforge:mapsforge-core:0.25.0")
//    implementation ("org.mapsforge:mapsforge-map:0.25.0")
//    implementation ("org.mapsforge:mapsforge-map-reader:0.25.0")
//    implementation ("org.mapsforge:mapsforge-themes:0.25.0")
//
//    implementation ("org.mapsforge:mapsforge-map-android:0.25.0")

    implementation("com.github.mapsforge.mapsforge:mapsforge-core:0.28.0")
    implementation("com.github.mapsforge.mapsforge:mapsforge-map:0.28.0")
    implementation("com.github.mapsforge.mapsforge:mapsforge-map-reader:0.28.0")
    implementation("com.github.mapsforge.mapsforge:mapsforge-themes:0.28.0")
    implementation("com.github.mapsforge.mapsforge:mapsforge-map-android:0.28.0")

//    implementation("mil.nga.geopackage:geopackage-android:6.7.4")
    implementation("mil.nga.geopackage:geopackage-android:6.7.5")
//    {
////        // It's good practice to repeat the excludes here if you repeated them
////        // in the osmdroid-geopackage module, for consistency and to ensure
////        // only what you need is included.
////        exclude group: 'com.google.android.gms'
////        exclude group: 'com.google.maps.android'
////        exclude group: 'com.android.support', module: 'support-v13'
////
////        // *** IMPORTANT: Make sure this exclude is REMOVED here too ***
////        // exclude group: 'com.j256.ormlite'
//    }

}