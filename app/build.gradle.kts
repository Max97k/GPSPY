import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
    alias(libs.plugins.spotless)
    alias(libs.plugins.licensee)
    alias(libs.plugins.cyclonedx.bom)
}

android {
    namespace = "com.gpsspy.gpstracker"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.gpsspy.gpstracker"
        minSdk = 37
        targetSdk = 37
        versionCode = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 199
        versionName = (project.findProperty("versionName") as? String) ?: "1.2.99"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
                    ?: file("${layout.buildDirectory.get()}/release.keystore").takeIf { it.exists() }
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
        buildConfig = true
    }
    androidResources {
        generateLocaleConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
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

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.material.icons.extended)

    // Play Services Location, Wearable & In-App Updates
    implementation(libs.play.services.location)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.google.app.update)

    // Room 3
    implementation(libs.androidx.room3.runtime)
    implementation(libs.androidx.sqlite.framework)
    ksp(libs.androidx.room3.compiler)

    // DataStore Preferences
    implementation(libs.androidx.datastore.preferences)

    // Dagger Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    ksp(libs.kotlin.metadata.jvm)
    annotationProcessor(libs.kotlin.metadata.jvm)
    implementation(libs.androidx.hilt.navigation.compose)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

spotless {
    kotlin {
        target("src/**/*.kt")
        licenseHeaderFile(rootProject.file("spotless/copyright.kt"))
    }
}

licensee {
    allow("Apache-2.0")
    allow("BSD-3-Clause")
    allowUrl("https://developer.android.com/studio/terms.html") {
        because("Android SDK Terms of Service (Google Play Services transitive dependency)")
    }
    allowUrl("https://developer.android.com/guide/playcore/license") {
        because("Play Core SDK Terms of Service (Google Play In-App Updates)")
    }
    bundleAndroidAsset = true
}

tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
    includeConfigs = listOf("releaseRuntimeClasspath")
    projectType = org.cyclonedx.model.Component.Type.APPLICATION
    componentGroup = "com.max97k"
    componentName = "gpspy"
    componentVersion = android.defaultConfig.versionName
    componentDescription = "GPSPY — Offline-first, high-accuracy 3D trajectory tracking app for Android"
    organizationalEntity = org.cyclonedx.model.OrganizationalEntity().apply {
        name = "Max97k"
        urls = listOf("https://github.com/Max97k/GPSPY")
    }
    licenseChoice = org.cyclonedx.model.LicenseChoice().apply {
        addLicense(
            org.cyclonedx.model.License().apply {
                id = "Apache-2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0"
            }
        )
    }
    includeLicenseText = false
    jsonOutput = layout.buildDirectory.file("reports/sbom.json")
    xmlOutput.unsetConvention()
}
