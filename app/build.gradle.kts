plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.lab06_doancuoiky"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.lab06_doancuoiky"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
    }

    androidResources {
        noCompress += "tflite"
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    // TensorFlow Lite để chạy model .tflite offline
    implementation("org.tensorflow:tensorflow-lite:2.17.0")

    // Gson để đọc diseases_info.json và lưu lịch sử quét
    implementation("com.google.code.gson:gson:2.10.1")

    // ExifInterface để tự động xoay ảnh chụp từ camera đúng chiều
    implementation("androidx.exifinterface:exifinterface:1.3.7")
}