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

package com.esri.arcgismaps.kotlin.build_logic.convention

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.google.android.libraries.mapsplatform.secrets_gradle_plugin.SecretsPluginExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.ListProperty
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.dependencies
import javax.inject.Inject

private const val toolkitDimension = "toolkitModule"
private const val sourceFlavor = "buildWithSourceCode"
private const val artifactsFlavor = "buildWithMavenArtifacts"

class MicroappConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            with(pluginManager) {
                apply(libs.pluginId("android-application"))
                apply(libs.pluginId("compose-compiler"))
                apply(KotlinAndroidConventionPlugin::class.java)
                apply(libs.pluginId("gradle-secrets"))
            }
            val microapp = extensions.create<MicroappExtension>("microapp")

            configure<SecretsPluginExtension> {
                // this file doesn't contain secrets, it just provides defaults which can be committed into git.
                defaultPropertiesFileName = "secrets.defaults.properties"
            }

            extensions.configure<ApplicationExtension> {
                compileSdk = libs.intVersion("compileSdk")

                defaultConfig {
                    vectorDrawables {
                        useSupportLibrary = true
                    }
                    minSdk = libs.intVersion("minSdk")
                    targetSdk = libs.intVersion("targetSdk")
                    versionCode = 1
                    versionName = "1.0"

                }

                buildTypes {
                    release {
                        isMinifyEnabled = false
                        proguardFiles(
                            getDefaultProguardFile("proguard-android-optimize.txt"),
                            "proguard-rules.pro"
                        )
                    }
                }

                packaging {
                    resources {
                        excludes += "/META-INF/{AL2.0,LGPL2.1}"
                    }
                }

                buildFeatures {
                    compose = true
                    buildConfig = true
                }

                flavorDimensions += toolkitDimension

                productFlavors {
                    create(sourceFlavor) {
                        dimension = toolkitDimension
                        isDefault = true
                    }
                    create(artifactsFlavor) {
                        dimension = toolkitDimension
                    }
                }
            }

            extensions.configure<ApplicationAndroidComponentsExtension> {
                beforeVariants { variant ->
                    variant.deviceTests.values.forEach { it.enable = false }
                }
            }

            val toolkitBom = dependencies.platform(arcgis.findLibrary("toolkitBom").get())
            val composeBom = dependencies.platform(libs.findLibrary("androidx-compose-bom").get())
            dependencies {
                add("implementation", project(":microapps-lib"))
                add("implementation", arcgis.findLibrary("mapsSdk").get())
                add(
                    "${artifactsFlavor}Implementation",
                    toolkitBom
                )
                add("implementation", composeBom)
                add("implementation", libs.findLibrary("androidx-material-icons-core").get())
                add("implementation", libs.findBundle("composeCore").get())
                add("implementation", libs.findBundle("core").get())
                add("implementation", libs.findLibrary("androidx-activity-compose").get())
            }

            val sourceComponentDependencies = microapp.toolkitComponents.map { components ->
                components.map { component ->
                    dependencies.project(mapOf("path" to ":$component"))
                }
            }
            val toolkitGroup = requiredProperty("artifactoryGroupId")
            val toolkitBase = requiredProperty("artifactoryArtifactBaseId")
            val artifactComponentDependencies = microapp.toolkitComponents.map { components ->
                components.map { component ->
                    dependencies.create("$toolkitGroup:$toolkitBase-$component")
                }
            }
            configurations.matching {
                it.name == "${sourceFlavor}Implementation"
            }.configureEach {
                dependencies.addAllLater(sourceComponentDependencies)
            }
            configurations.matching {
                it.name == "${artifactsFlavor}Implementation"
            }.configureEach {
                dependencies.addAllLater(artifactComponentDependencies)
            }
        }
    }
}

abstract class MicroappExtension @Inject constructor(objects: ObjectFactory) {
    val toolkitComponents: ListProperty<String> = objects.listProperty(String::class.java).convention(emptyList())
}
