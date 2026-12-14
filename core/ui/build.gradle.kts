plugins {
    id("minigames.android.library")
    id("minigames.android.compose")
}

android {
    namespace = "pe.net.libre.minigames.core.ui"
}

dependencies {
    // GameHost exposes GameStorage, so every game that sees the contract sees core:data.
    api(project(":core:data"))
    // FixedStepLoop shows up in GameCanvas's signature.
    api(project(":core:engine"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
