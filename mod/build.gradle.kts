plugins {
    id("com.android.library") version "8.7.0"
}

android {
    namespace = "com.fasdeq13.airtok"
    compileSdk = 36

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}
