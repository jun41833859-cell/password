
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

android {
    signingConfigs {
        create("released") {
            storeFile = file("D:\\1\\my")
        }
    }
    namespace = "com.example.my"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.my"
        minSdk = 28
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
    buildFeatures {
        viewBinding = true
    }

    packaging {
        resources {
            excludes += "/META-INF/INDEX.LIST"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "/META-INF/io.netty.versions.properties"
        }
    }
}




dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation("androidx.window:window:1.1.0")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("com.github.chrisbanes:PhotoView:2.3.0")
    implementation("com.github.bumptech.glide:glide:5.0.5")
    implementation("androidx.biometric:biometric:1.2.0-alpha05")
    
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    
    implementation(libs.okhttp)
    implementation(libs.gson)
    
    // AWS S3 SDK v2
    implementation("software.amazon.awssdk:s3:2.21.44")
    implementation("software.amazon.awssdk:auth:2.21.44")
    implementation("software.amazon.awssdk:regions:2.21.44")
    implementation("software.amazon.awssdk:url-connection-client:2.21.44")
    
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    implementation("androidx.viewpager2:viewpager2:1.0.0")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}