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

import com.esri.arcgismaps.kotlin.build_logic.convention.VersionProvider
import com.esri.arcgismaps.kotlin.build_logic.convention.toolkitProjects
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.dependencies

class ArcGISMapsBomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        with(pluginManager) {
            // Platform  publishing
            apply("maven-publish")
            apply("java-platform")
        }

        // Find these in properties passed through command line
        // or read from GRADLE_HOME/gradle.properties or local gradle.properties
        val artifactoryGroupId = property("artifactoryGroupId").toString()
        val artifactoryArtifactBaseId = property("artifactoryArtifactBaseId").toString()
        val artifactoryUrl = property("artifactoryUrl").toString()
        val artifactoryUsername = property("artifactoryUsername").toString()
        val artifactoryPassword = property("artifactoryPassword").toString()

        // Use centralized version provider, publish using internal `buildnum.txt` as source
        val artifactVersionProvider = VersionProvider.artifactVersionProvider(project, true)
        val artifactoryArtifactId = "$artifactoryArtifactBaseId-${project.name}"

        /**
         * Maven publication configuration for aar and pom file. Run as follows:
         * ./gradlew publishAarPublicationToMavenRepository -PartifactoryUsername=<username> -PartifactoryPassword=<password>
         *
         * More details:
         * https://docs.gradle.org/current/userguide/publishing_maven.html
         */
        extensions.configure(PublishingExtension::class.java) {
            publications {
                create("bom", MavenPublication::class.java) {
                    groupId = artifactoryGroupId
                    artifactId = artifactoryArtifactId
                    version = artifactVersionProvider.get()

                    from(components.getByName("javaPlatform"))
                }
            }
            repositories {
                maven {
                    url = uri(artifactoryUrl)
                    credentials {
                        username = artifactoryUsername
                        password = artifactoryPassword
                    }
                }
            }
        }

        val componentConstraints = toolkitProjects().map { component ->
            "$artifactoryGroupId:$artifactoryArtifactBaseId-${component.name}:${artifactVersionProvider.get()}"
        }
        dependencies {
            constraints {
                componentConstraints.forEach { dependency ->
                    add("api", dependency)
                }
            }
        }
    }
}
