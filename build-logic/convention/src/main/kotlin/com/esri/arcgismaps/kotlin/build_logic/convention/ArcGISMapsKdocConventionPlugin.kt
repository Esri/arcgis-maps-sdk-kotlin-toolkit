/*
 *
 *  Copyright 2025 Esri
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

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.dokka.gradle.DokkaExtension
import org.jetbrains.dokka.gradle.engine.plugins.DokkaVersioningPluginParameters

class ArcGISMapsKdocConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        with(pluginManager) {
            apply(libs.findPlugin("android-library").get().get().pluginId)
            apply(libs.findPlugin("dokka").get().get().pluginId)
            apply(KotlinBaseConventionPlugin::class.java)
        }

        extensions.configure<LibraryExtension> {
            compileSdk = libs.findVersion("compileSdk").get().requiredVersion.toInt()
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            defaultConfig {
                minSdk = libs.findVersion("minSdk").get().requiredVersion.toInt()
            }
        }

        val composeBom = dependencies.platform(libs.findLibrary("androidx-compose-bom").get())
        dependencies {
            add("dokkaPlugin", libs.findLibrary("dokka.versioning").get())
            add("implementation", arcgis.findLibrary("mapsSdk").get())
            add("implementation", composeBom)
            add("implementation", libs.findBundle("composeCore").get())
        }

        //./gradlew :kdoc:dokkaGenerate
        // doc output will be under `kdoc/build/dokka/html`
        extensions.configure<DokkaExtension> {
            pluginsConfiguration.withType<DokkaVersioningPluginParameters>().configureEach {
                // Use centralized version provider
                version.set(VersionProvider.artifactVersionProvider(project))
            }

            moduleName.set("arcgis-maps-kotlin-toolkit")

            dokkaSourceSets.configureEach {
                sourceRoots.from(toolkitProjects().map { it.file("src/main/java") })
                perPackageOption {
                    matchingRegex.set(".*internal.*")
                    suppress.set(true)
                }
                reportUndocumented.set(true)
            }
        }
    }
}
