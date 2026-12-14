plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services) // читає google-services.json
}

android {
    namespace = "com.example.messenger"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.messenger"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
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
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.recyclerview)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.database)
}
