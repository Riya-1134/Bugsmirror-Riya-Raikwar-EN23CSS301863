import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.riskchecker"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        // Shipped inside the AAR so a host app that turns on minify (R8) keeps our public API.
        consumerProguardFiles("consumer-rules.pro")
    }

    // A library has no targetSdk of its own; these make lint and tests assume 36.
    lint {
        targetSdk = 36
    }
    testOptions {
        targetSdk = 36
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // No runtime dependencies: the library only uses the Android framework.
    testImplementation("junit:junit:4.13.2")
}
