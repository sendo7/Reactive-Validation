// validation-lib — shared reactive validation library (pure + FormViewModel)
// Android library, Kotlin DSL, single module. Consumed by android-compose + android-xml
// via Gradle composite build (includeBuild). Auto-substituted by root project name.
plugins {
    id("com.android.library") version "8.5.2"
    id("org.jetbrains.kotlin.android") version "1.9.24"
}

android {
    namespace = "com.example.reactivevalidation.lib"
    compileSdk = 34

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

group = "com.example.reactivevalidation"

dependencies {
    // api → exposed to consumers (apps get ViewModel/viewModelScope/StateFlow transitively)
    api("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.2")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Unit test
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("com.google.truth:truth:1.4.2")
}
