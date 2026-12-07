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

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.api.publish.maven.plugins.MavenPublishPlugin
import org.gradle.kotlin.dsl.configure
import java.net.URI

/**
 * Configures publication of one release Android library variant to internal Maven and Maven Local.
 * The BOM uses its separate `java-platform` publication convention.
 */
class ToolkitPublicationConventionPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val groupId = project.requiredProperty("artifactoryGroupId")
        val artifactId = "${project.requiredProperty("artifactoryArtifactBaseId")}-${project.name}"
        val repositoryUrl = project.requiredProperty("artifactoryUrl")
        val username = project.requiredProperty("artifactoryUsername")
        val password = project.requiredProperty("artifactoryPassword")
        val artifactVersion = VersionProvider.artifactVersionProvider(project, isInternal = true)

        project.pluginManager.apply(MavenPublishPlugin::class.java)
        project.extensions.configure<PublishingExtension> {
            repositories {
                maven {
                    name = "arcgisInternal"
                    url = URI.create(repositoryUrl)
                    credentials {
                        this.username = username
                        this.password = password
                    }
                }
            }
        }

        project.components.configureEach releaseComponent@{
            if (name != "release") return@releaseComponent

            project.extensions.configure<PublishingExtension> {
                publications.create(
                    project.name,
                    MavenPublication::class.java
                ) {
                    this.groupId = groupId
                    this.artifactId = artifactId
                    this.version = artifactVersion.get()

                    from(this@releaseComponent)
                }
            }
        }

        project.tasks.matching { task ->
            task.name == "publish${project.name.replaceFirstChar { it.uppercase() }}PublicationToMavenRepository"
                || task.name == "publishToMavenLocal"
        }.configureEach {
            dependsOn("assembleRelease")
        }
    }
}
