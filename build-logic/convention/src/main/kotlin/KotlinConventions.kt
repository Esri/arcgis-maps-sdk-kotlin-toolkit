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

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.internal.Actions.with
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.kotlinExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * A plugin to apply to all projects. It is applied by other convention plugins for microapps
 * and components.
 *
 * @since 300.2.0
 */
@Suppress("UNUSED")
class KotlinConventions : Plugin<Project> {
    override fun apply(target: Project) {
        target.kotlinExtension.jvmToolchain(17)

        with(target) {
            tasks.withType(KotlinCompile::class.java).configureEach {
                compilerOptions {
                    allWarningsAsErrors.set(true)
                    freeCompilerArgs.add("-Xreturn-value-checker=disable")
                    jvmTarget.set(JvmTarget.JVM_17)
                }
            }
        }
    }
}
