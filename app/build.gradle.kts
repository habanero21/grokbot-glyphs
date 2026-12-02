import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

fun releaseSigningPropertiesFile(): File? {
    val fromEnv = System.getenv("RELEASE_SIGNING_PROPERTIES")
    val fromGradle = project.findProperty("release.signing.properties") as String?
    val fromLocal = run {
        val local = rootProject.file("local.properties")
        if (!local.exists()) return@run null
        val props = Properties()
        local.inputStream().use { props.load(it) }
        props.getProperty("release.signing.properties")
    }
    val path = listOf(fromEnv, fromGradle, fromLocal).firstOrNull { !it.isNullOrBlank() }
    return path?.let { File(it) }
}

android {
    namespace = "dev.adam.grokbotglyphs"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.adam.grokbotglyphs"
        minSdk = 34
        targetSdk = 35
        versionCode = 3
        versionName = "1.0.2"
    }

    val signingPropsFile = releaseSigningPropertiesFile()
    signingConfigs {
        if (signingPropsFile != null) {
            create("release") {
                require(signingPropsFile.isFile) {
                    "Release signing properties not found: ${signingPropsFile.absolutePath}"
                }
                val props = Properties()
                signingPropsFile.inputStream().use { props.load(it) }
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (signingPropsFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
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
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.kotlinx.coroutines.android)
    implementation(files("libs/GlyphMatrixSDK.aar"))
    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}
