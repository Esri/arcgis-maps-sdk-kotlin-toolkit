import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    `kotlin-dsl`
    `maven-publish`
}

group = "com.esri.arcgismaps.kotlin.build_logic.convention"

val targetJvm = libs.versions.jvmTarget.get()
java {
    sourceCompatibility = JavaVersion.toVersion(targetJvm)
    targetCompatibility = JavaVersion.toVersion(targetJvm)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(targetJvm))
    }
}

dependencies {
    compileOnly(gradleApi())
    compileOnly(libs.android.gradle.api)
    compileOnly(libs.bcv.implementation)
    compileOnly(libs.kotlin.gradle)
    compileOnly(libs.secrets.gradle.plugin)
    implementation(libs.dokka.gradle.plugin)
}

tasks {
    validatePlugins {
        enableStricterValidation = true
        failOnWarning = true
    }
}

gradlePlugin {
    plugins {
        register("toolkit") {
            id = libs.plugins.arcgismaps.kotlin.toolkit.get().pluginId
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.ToolkitConventionPlugin"
        }
        register("androidCompiler") {
            id = libs.plugins.arcgismaps.kotlin.android.compiler.get().pluginId
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.KotlinAndroidConventionPlugin"
        }
        register("kdoc") {
            id = libs.plugins.arcgismaps.kotlin.kdoc.get().pluginId
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.ArcGISMapsKdocConventionPlugin"
        }
        register("bom") {
            id = libs.plugins.arcgismaps.kotlin.bom.get().pluginId
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.ArcGISMapsBomConventionPlugin"
        }
        register("microapp") {
            id = libs.plugins.arcgismaps.kotlin.microapp.get().pluginId
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.MicroappConventionPlugin"
        }
    }
}

