plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "ir.gamedns"
    compileSdk = 35
    defaultConfig { applicationId = "ir.gamedns"; minSdk = 24; targetSdk = 35; versionCode = 1; versionName = "1.0" }
    signingConfigs {
        create("release") {
            storeFile = rootProject.file("release.p12")
            storeType = "pkcs12"
            storePassword = System.getenv("KEY_PASS")
            keyAlias = "kora"
            keyPassword = System.getenv("KEY_PASS")
        }
    }
    buildTypes {
        release {
            isDebuggable = false
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
    }
    lint { checkReleaseBuilds = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
