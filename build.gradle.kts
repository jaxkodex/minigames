// Top-level build file. Module defaults live in build-logic.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.detekt) apply false
}

// Static analysis on every module, with one shared config. `check` runs it, and so does CI.
subprojects {
    pluginManager.apply("io.gitlab.arturbosch.detekt")
    extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        config.setFrom("${rootProject.projectDir}/detekt.yml")
        buildUponDefaultConfig = true
        baseline = file("$projectDir/detekt-baseline.xml")
    }
    dependencies {
        add("detektPlugins", rootProject.libs.detekt.compose)
    }
    // Detekt 1.23 rejects the newest JDK targets, so pin it to what the modules compile for.
    tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach { jvmTarget = "11" }
    tasks.matching { it.name == "check" }.configureEach { dependsOn("detekt") }
}
