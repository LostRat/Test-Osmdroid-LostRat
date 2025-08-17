plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.pdxzone.test_osmdroid_lostrat"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.pdxzone.test_osmdroid_lostrat"
        minSdk = 23
        targetSdk = 36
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
}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    implementation("com.github.lostrat.osmdroid-lostrat:osmdroid-android:master-SNAPSHOT")
    implementation("com.github.lostrat.osmdroid-lostrat:osmdroid-mapsforge:master-SNAPSHOT")

    implementation ("org.mapsforge:mapsforge-core:0.25.0")
    implementation ("org.mapsforge:mapsforge-map:0.25.0")
    implementation ("org.mapsforge:mapsforge-map-reader:0.25.0")
    implementation ("org.mapsforge:mapsforge-themes:0.25.0")

    implementation ("org.mapsforge:mapsforge-map-android:0.25.0")


}