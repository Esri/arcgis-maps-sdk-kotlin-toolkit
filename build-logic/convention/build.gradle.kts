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
        register("androidApplicationCompose") {
            id = "arcgismaps.android.application.compose"
            implementationClass = "AndroidApplicationComposeConventionPlugin"
        }
        register("androidApplication") {
            id = "arcgismaps.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibraryCompose") {
            id = "arcgismaps.android.library.compose"
            implementationClass = "AndroidLibraryComposeConventionPlugin"
        }
        register("androidLibrary") {
            id = "arcgismaps.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("arcgismapsKotlinToolkit") {
            id = "arcgismaps.kotlin.toolkit"
            implementationClass = "ArcGISMapsKotlinToolkitConventionPlugin"
        }
        register("arcGISMapsKotlinSDK") {
            id = "arcgismaps.kotlin.sdk"
            implementationClass = "ArcGISMapsKotlinSDKConventionPlugin"
        }
        register("arcGISMapsKdoc") {
            id = "arcgismaps.kotlin.kdoc.convention"
            implementationClass = "ArcGISMapsKdocConventionPlugin"
        }
        register("arcGISMapsBom") {
            id = "arcgismaps.kotlin.bom.convention"
            implementationClass = "ArcGISMapsBomConventionPlugin"
        }
        register("kotlinConvention") {
            id = "kotlin-convention-plugin"
            implementationClass = "KotlinConventions"
        }

        register("componentConventions") {
            id = "component-convention-plugin"
            implementationClass = "ComponentConventions"
        }

        register("microappConvention") {
            id = "microapp-convention-plugin"
            implementationClass = "MicroappConventionPlugin"
        }

        register("artifactDeploy") {
            group = "internal"
            id = "artifact-deploy"
            implementationClass = "ArtifactPublisher"
        }
    }
}

