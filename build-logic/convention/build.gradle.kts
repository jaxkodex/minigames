plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidLibrary") {
            id = "minigames.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "minigames.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("game") {
            id = "minigames.game"
            implementationClass = "GameConventionPlugin"
        }
        register("jvmLibrary") {
            id = "minigames.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
    }
}
