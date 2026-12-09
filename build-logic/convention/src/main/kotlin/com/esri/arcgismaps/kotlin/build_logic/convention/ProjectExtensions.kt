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

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal val Project.arcgis: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("arcgis")

internal fun VersionCatalog.pluginId(alias: String): String =
    findPlugin(alias).orElseThrow { IllegalArgumentException("Missing plugin alias '$alias' in catalog '$name'") }
        .get().pluginId

internal fun VersionCatalog.intVersion(alias: String): Int =
    findVersion(alias).orElseThrow { IllegalArgumentException("Missing version '$alias' in catalog '$name'") }
        .requiredVersion.toInt()

internal fun Project.requiredProperty(name: String): String =
    providers.gradleProperty(name).orNull
        ?: findProperty(name)?.toString()
        ?: error("Missing required project property '$name'")

internal fun Project.getExtraProperty(name: String): Any? =
    extensions.extraProperties.properties[name]

internal fun Project.toolkitProjects(): List<Project> {
    val toolkitDirectory = rootProject.projectDir.toPath()
        .resolve("toolkit")
        .toAbsolutePath()
        .normalize()
    return rootProject.subprojects.filter { project ->
        project.projectDir.toPath().toAbsolutePath().normalize().startsWith(toolkitDirectory)
    }
}
