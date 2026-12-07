import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    `kotlin-dsl`
    `maven-publish`
}

group = "com.esri.arcgismaps.kotlin.build_logic.convention"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    compileOnly(gradleApi())
    compileOnly(libs.android.gradle.plugin)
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
        register("toolkitComponent") {
            id = "arcgismaps.kotlin.toolkit.component"
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.ToolkitComponentConventionPlugin"
        }
        register("arcgismapsKotlinToolkit") {
            id = "arcgismaps.kotlin.toolkit"
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.ToolkitLibraryConventionPlugin"
        }
        register("kotlinBase") {
            id = "arcgismaps.kotlin.jvm"
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.KotlinBaseConventionPlugin"
        }
        register("arcGISMapsKdoc") {
            id = "arcgismaps.kotlin.kdoc.convention"
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.ArcGISMapsKdocConventionPlugin"
        }
        register("arcGISMapsBom") {
            id = "arcgismaps.kotlin.bom.convention"
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.ArcGISMapsBomConventionPlugin"
        }
        register("microappConvention") {
            id = "microapp-convention-plugin"
            implementationClass = "com.esri.arcgismaps.kotlin.build_logic.convention.MicroappConventionPlugin"
        }
    }
}

