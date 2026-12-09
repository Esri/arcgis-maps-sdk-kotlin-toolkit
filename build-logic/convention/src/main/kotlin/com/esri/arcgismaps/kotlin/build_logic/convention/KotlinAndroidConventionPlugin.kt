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

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** Configures the Java and Kotlin compiler targets for Android projects. */
class KotlinAndroidConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        val targetJvm = target.libs.intVersion("jvmTarget")
        target.extensions.configure<CommonExtension> {
            compileOptions.apply {
                sourceCompatibility = JavaVersion.toVersion(targetJvm)
                targetCompatibility = JavaVersion.toVersion(targetJvm)
            }
        }
        target.extensions.configure<KotlinAndroidProjectExtension> {
            jvmToolchain(targetJvm)
            compilerOptions {
                allWarningsAsErrors.set(true)
                jvmTarget.set(JvmTarget.fromTarget(targetJvm.toString()))
            }
        }
    }
}
