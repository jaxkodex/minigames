import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * A game module: Android library with Compose, wired to every core module.
 * Games may depend on core only, never on another game.
 */
class GameConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("minigames.android.library")
        pluginManager.apply("minigames.android.compose")
        dependencies {
            add("implementation", project(":core:engine"))
            add("implementation", project(":core:data"))
            add("implementation", project(":core:ui"))
            add("implementation", libs.lib("androidx-activity-compose"))
            add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
            add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
        }
    }
}
