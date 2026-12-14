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
    implementation(libs.androidx.lifecycle.runtime.compose)
}
