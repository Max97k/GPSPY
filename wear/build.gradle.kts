import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.gpsspy.gpstracker.wear"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.gpsspy.gpstracker" // Must match mobile app exactly for paired communication
        minSdk = 37
        targetSdk = 37
        versionCode = (project.findProperty("wearVersionCode") as? String)?.toIntOrNull() ?: 10199
        versionName = (project.findProperty("versionName") as? String) ?: "1.2.99"
    }

    val keystorePropsFile = rootProject.file("keystore.properties")
    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                val props = Properties().apply {
                    keystorePropsFile.inputStream().use { load(it) }
                }
                val propStoreFile = props.getProperty("storeFile")?.takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
                if (propStoreFile != null && propStoreFile.exists()) {
                    storeFile = propStoreFile
                    storePassword = props.getProperty("storePassword")
                    keyAlias = props.getProperty("keyAlias")
                    keyPassword = props.getProperty("keyPassword")
                }
            }
            if (storeFile == null) {
                val keystoreFile = project.findProperty("android.signingConfigs.release.storeFile")?.let { file(it) }
                    ?: file("${rootDir}/app/build/release.keystore").takeIf { it.exists() }
                    ?: file("${rootDir}/release.keystore").takeIf { it.exists() }
                if (keystoreFile != null && keystoreFile.exists()) {
                    storeFile = keystoreFile
                    storePassword = (project.findProperty("android.signingConfigs.release.storePassword") as String?)
                        ?: System.getenv("KEYSTORE_PASSWORD")
                        ?: System.getenv("STORE_PASSWORD")
                    keyAlias = (project.findProperty("android.signingConfigs.release.keyAlias") as String?)
                        ?: System.getenv("KEY_ALIAS")
                    keyPassword = (project.findProperty("android.signingConfigs.release.keyPassword") as String?)
                        ?: System.getenv("KEY_PASSWORD")
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val releaseKeystore = signingConfigs.getByName("release").storeFile
            if (releaseKeystore != null && releaseKeystore.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.play.services.wearable)
    implementation(libs.play.services.location)
    implementation(libs.kotlinx.coroutines.play.services)
    
    // Compose for Wear OS
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)
    
    // Lifecycle
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    
    // Icons
    implementation(libs.androidx.compose.material.icons.extended)
    
    // Wear Core / Ambient Mode / Ongoing Activity
    implementation(libs.androidx.wear)
    implementation(libs.androidx.wear.ongoing)
}
