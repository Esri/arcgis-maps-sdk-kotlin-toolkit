/*
 *
 *  Copyright 2026 Esri
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */


plugins {
    alias(libs.plugins.binary.compatibility.validator) apply true
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    alias(libs.plugins.kotlin.convention.plugin)
    id("artifact-deploy")
}
/**
 * Include this if any internal-only tests are required
 */
val toolkitTests = project.findProperty("toolkitTestDir") as String
kotlin {
    jvmToolchain(17)
}

android {
    namespace = "com.arcgismaps.toolkit.orientedimageryviewer"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    buildFeatures {
        compose = true
    }

    sourceSets {
        var file = file("$toolkitTests/${project.name}/androidTest")
        if (file.exists()) {
            named("androidTest") {
                kotlin {
                    directories += "$toolkitTests/${project.name}/androidTest"
                }
                java {
                    directories += "$toolkitTests/${project.name}/androidTest"
                }
            }
        }

        file = file("$toolkitTests/${project.name}/test")
        if (file.exists()) {
            named("test") {
                kotlin {
                    directories += "$toolkitTests/${project.name}/test"
                }
                java {
                    directories += "$toolkitTests/${project.name}/test"
                }
            }
        }
    }

    // If this were not an android project, we would just write `explicitApi()` in the Kotlin scope.
    // but as an android project could write `freeCompilerArgs = listOf("-Xexplicit-api=strict")`
    // in the kotlinOptions above, but that would enforce api rules on the test code, which we don't want.
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        if ("Test" !in name) {
            compilerOptions {
                freeCompilerArgs.add("-Xexplicit-api=strict")
            }
        }
    }

    /**
     * Configures the test report for connected (instrumented) tests to be copied to a central
     * folder in the project's root directory.
     */
    testOptions {
        targetSdk = libs.versions.compileSdk.get().toInt()
        val connectedTestReportsPath: String by project
        reportDir = "$connectedTestReportsPath/${project.name}"
    }
}

apiValidation {
    // Compose generates public singletons for internal composable lambdas.
    // Remove when https://github.com/Kotlin/binary-compatibility-validator/issues/74 is resolved.
    ignoredClasses.addAll(
        listOf(
            "com.arcgismaps.toolkit.orientedimageryviewer.ComposableSingletons\$OrientedimageryViewerKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ComposableSingletons\$ExploreButtonKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ComposableSingletons\$ImageInfoButtonKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ComposableSingletons\$MarkerSelectionKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ComposableSingletons\$MarkerToolsButtonKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ComposableSingletons\$ModeSelectionButtonKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ComposableSingletons\$OrientedImageryKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ComposableSingletons\$OverlaySelectionButtonKt",
            "com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.material3.ComposableSingletons\$ModalBottomSheetKt"
        )
    )
}

dependencies {
    api(arcgis.mapsSdk)
    api(project(":geoview-compose"))
    implementation(project(":popup"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.bundles.composeCore)
    implementation(libs.bundles.core)
    implementation(libs.bundles.icons)
    implementation(libs.androidx.activity.compose)
    implementation(libs.sceneview) {
        // Popup's Parcelize runtime replaces the legacy parcel classes pulled in by Fuel.
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
    }
    testImplementation(libs.bundles.unitTest)
    androidTestImplementation(libs.bundles.composeTest)
    androidTestImplementation(libs.mockk.android)
    debugImplementation(libs.bundles.debug)
}
