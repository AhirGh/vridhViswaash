plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    // Firebase config reader. The app module only applies it when app/google-services.json exists.
    id("com.google.gms.google-services") version "4.4.2" apply false
}
