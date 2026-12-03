/*
 *
 *  Copyright 2024 Esri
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

import java.time.Year

plugins {
    alias(libs.plugins.arcgismaps.kotlin.kdoc.convention)
}

val versionNumber = providers.gradleProperty("versionNumber").orNull
    ?: rootProject.findProperty("versionNumber")?.toString()
    ?: rootProject.findProperty("sdkVersionNumber")?.toString()
    ?: error("Missing SDK version for KDoc")

tasks {
    // Runs after Dokka generation. Changes string "arcgis-maps-kotlin-toolkit" to "ArcGIS Maps SDK for Kotlin Toolkit" in
    // index.html only. Will display product name at the top of the landing page,
    // Using moduleName.set("ArcGIS Maps SDK for Kotlin Toolkit"), results in URLs too long. So we use moduleName.set("arcgis-maps-kotlin-toolkit"),
    // which results in a URL like this:
    // https://developers.arcgis.com/kotlin/toolkit-api-reference/arcgis-maps-kotlin-toolkit/com.arcgismaps.toolkit.geoviewcompose/-map-view.html.
    // Then this task changes "arcgis-maps-kotlin-toolkit" to "ArcGIS Maps SDK for Kotlin Toolkit" in the index.html only,
    // for display purposes.
    register("replaceToolkitApiRefName") {
        doLast {
            val indexFile = file("build/dokka/html/index.html")
            val newName = indexFile.readText()
                .replace(Regex(">arcgis-maps-kotlin-toolkit</"), ">ArcGIS Maps SDK for Kotlin Toolkit</")
            indexFile.writeText(newName)
        }
    }
}

// To generate the KDoc for Toolkit project, run: `./gradlew :kdoc:dokkaGenerate`
dokka {
    dokkaPublications.html {
        pluginsConfiguration.versioning {
            version = versionNumber
        }
        pluginsConfiguration.html {
            separateInheritedMembers = true
            failOnWarning = false
        }
        moduleName.set("arcgis-maps-kotlin-toolkit")
        moduleVersion.set(versionNumber)

        dokkaSourceSets.configureEach {
            perPackageOption {
                matchingRegex.set(".*internal.*")
                suppress.set(true)
                reportUndocumented = true
            }
        }
        pluginsConfiguration.html {
            footerMessage.set("Copyright © ${Year.now().value} Esri. All Rights Reserved.")
            homepageLink = "https://developers.arcgis.com/kotlin/"
            customAssets.from(
                project.layout.projectDirectory.file("dokka-assets/logo-icon.svg")
            )
        }
    }
}

val dokkaGenerationTasks = setOf(
    tasks.dokkaGenerate.get(),
    tasks.dokkaGenerateHtml.get(),
    tasks.dokkaGeneratePublicationHtml.get()
)
tasks.matching { it in dokkaGenerationTasks }.configureEach {
    finalizedBy(tasks.named("replaceToolkitApiRefName"))
}

android {
    namespace = "com.arcgismaps.toolkit.doc"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }
}
