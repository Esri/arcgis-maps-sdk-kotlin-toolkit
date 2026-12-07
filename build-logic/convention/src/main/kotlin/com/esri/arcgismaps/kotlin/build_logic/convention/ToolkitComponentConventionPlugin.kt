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

import com.android.build.api.dsl.LibraryExtension
import kotlinx.validation.ApiValidationExtension
import kotlinx.validation.KotlinApiBuildTask
import kotlinx.validation.KotlinApiCompareTask
import org.gradle.api.Action
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Copy
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Configures the shared Android, Kotlin, Compose, test, and API-validation settings for Toolkit
 * components and the non-published component starter.
 */
class ToolkitComponentConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val moduleName = name
        pluginManager.apply(libs.findPlugin("android-library").get().get().pluginId)
        pluginManager.apply(libs.findPlugin("compose-compiler").get().get().pluginId)
        pluginManager.apply(KotlinBaseConventionPlugin::class.java)
        pluginManager.apply(libs.findPlugin("binary-compatibility-validator").get().get().pluginId)

        extensions.configure<LibraryExtension> {
            compileSdk = libs.findVersion("compileSdk").get().requiredVersion.toInt()
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            defaultConfig {
                minSdk = libs.findVersion("minSdk").get().requiredVersion.toInt()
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
                buildConfig = true
            }
            packaging {
                resources {
                    excludes += setOf(
                        "META-INF/LICENSE-notice.md",
                        "META-INF/LICENSE.md"
                    )
                }
            }
            testOptions {
                targetSdk = libs.findVersion("compileSdk").get().requiredVersion.toInt()
                val connectedTestReportsPath =
                    rootProject.property("connectedTestReportsPath").toString()
                reportDir = "$connectedTestReportsPath/$name"
            }
        }

        val composeBom = dependencies.platform(libs.findLibrary("androidx-compose-bom").get())
        dependencies {
            add("implementation", composeBom)
            add("implementation", libs.findBundle("composeCore").get())
            add("implementation", libs.findBundle("core").get())
            add("implementation", libs.findLibrary("androidx-activity-compose").get())
            add("testImplementation", libs.findBundle("unitTest").get())
            add("androidTestImplementation", libs.findBundle("composeTest").get())
            add("debugImplementation", libs.findBundle("debug").get())
        }

        pluginManager.withPlugin("org.jetbrains.kotlinx.binary-compatibility-validator") {
            pluginManager.withPlugin("com.android.library") {
                val apiValidation = extensions.getByType(ApiValidationExtension::class.java)
                val validationEnabled = {
                    !apiValidation.validationDisabled && moduleName !in apiValidation.ignoredProjects
                }
                val apiBuild = tasks.register(
                    "androidApiBuild",
                    KotlinApiBuildTask::class.java,
                    Action {
                        val releaseCompile = tasks.named(
                            "compileReleaseKotlin",
                            KotlinCompile::class.java
                        )
                        val releaseJavaCompile = tasks.named("compileReleaseJavaWithJavac")
                        dependsOn(releaseCompile, releaseJavaCompile)
                        inputClassesDirs.from(releaseCompile.map { it.outputs.files })
                        inputClassesDirs.from(releaseJavaCompile.map { it.outputs.files })
                        outputApiFile.set(
                            layout.buildDirectory.file("androidApiBuild/$moduleName.api")
                        )
                        onlyIf { validationEnabled() }
                    }
                )
                val apiCheck = tasks.register(
                    "androidApiCheck",
                    KotlinApiCompareTask::class.java,
                    Action {
                        group = "verification"
                        onlyIf { validationEnabled() }
                        projectApiFile.set(layout.projectDirectory.file("api/$moduleName.api"))
                        generatedApiFile.set(apiBuild.flatMap { it.outputApiFile })
                    }
                )
                val apiDump = tasks.register(
                    "androidApiDump",
                    Copy::class.java,
                    Action {
                        onlyIf { validationEnabled() }
                        from(apiBuild.flatMap { it.outputApiFile })
                        into(layout.projectDirectory.dir("api"))
                    }
                )

                tasks.maybeCreate("apiCheck").apply {
                    group = "verification"
                    dependsOn(apiCheck)
                }
                tasks.maybeCreate("apiDump").dependsOn(apiDump)
                tasks.named("check").configure { dependsOn(apiCheck) }

                val packagePrefix = "com.arcgismaps.toolkit.${moduleName.replace("-", ".")}"
                apiValidation.ignoredClasses.add("$packagePrefix.BuildConfig")
            }
        }
    }
}
