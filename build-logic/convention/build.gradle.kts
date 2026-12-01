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
        register("arcgismapsKotlinMicroapp") {
            id = "arcgismaps.kotlin.microapp"
            implementationClass = "ArcGISMapsKotlinMicroappConventionPlugin"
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
        register("arcGISMapsRoot") {
            id = "arcgismaps.kotlin.root.convention"
            implementationClass = "ArcGISMapsRootConventionPlugin"
        }

        // Since the build-logic-internal build is not included for non-internal developers,
        // plugins created there are not accessible to them. That means modules that
        // apply plugins from build-logic-internal (e.g., `android-integration-testing`)
        // would fail to compile.
        //
        // To avoid this, we register a placeholder plugin with the same ID in the
        // publicly accessible build-logic build. This lets non-internal developers
        // compile and work with the code, while internal developers get the real
        // implementation from build-logic-internal.
        register("androidIntegrationTesting") {
            id = libs.plugins.android.integration.testing.get().pluginId
            implementationClass = "EmptyPlugin"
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

