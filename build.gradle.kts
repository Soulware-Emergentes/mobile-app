// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    // Reads .env at the project root, falling back to .env.example, so builds get their settings
    // without committing them. See .env.example.
    alias(libs.plugins.dotenv)
}
