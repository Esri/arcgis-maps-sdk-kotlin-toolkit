/*
 *
 *  Copyright 2023 Esri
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

pluginManagement {
    includeBuild("build-logic")
    repositories {
        // the variables are duplicated here because the pluginManagement block is evaluated before
        // the rest of the settings.gradle.kts, so it can't access the variables defined in the
        // dependencyResolutionManagement block below.
        // This is a known limitation of Gradle's settings script evaluation order.
        val localProperties = java.util.Properties().apply {
            val localPropertiesFile = file("local.properties")
            if (localPropertiesFile.exists()) {
                load(localPropertiesFile.inputStream())
            }
        }

        val artifactoryUrl: String =
            providers.gradleProperty("artifactoryUrl").orNull
                ?: localProperties.getProperty("artifactoryUrl")
                ?: ""

        val artifactoryUsername: String =
            providers.gradleProperty("artifactoryUsername").orNull
                ?: localProperties.getProperty("artifactoryUsername")
                ?: ""

        val artifactoryPassword: String =
            providers.gradleProperty("artifactoryPassword").orNull
                ?: localProperties.getProperty("artifactoryPassword")
                ?: ""

        if (!artifactoryUrl.isBlank()) {
            maven {
                url = java.net.URI(artifactoryUrl)
                credentials {
                    username = artifactoryUsername
                    password = artifactoryPassword
                }
            }
        }
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

// For finalBuilds ignore the build number and pick up the released version of the SDK dependency
val finalBuild: Boolean = (providers.gradleProperty("finalBuild").orNull ?: "false")
    .run { this == "true" }

val localProperties = java.util.Properties().apply {
    val localPropertiesFile = file("local.properties")
    if (localPropertiesFile.exists()) {
        load(localPropertiesFile.inputStream())
    }
}

// The version of the ArcGIS Maps SDK for Kotlin dependency.
// First look for the version number provided via command line (for CI builds), if not found,
// take the one defined in gradle.properties.
// CI builds pass -PversionNumber=${BUILDVER}
val sdkVersionNumber: String =
    providers.gradleProperty("versionNumber").orNull
        ?: providers.gradleProperty("sdkVersionNumber").orNull
        ?: throw IllegalStateException("sdkVersionNumber must be set either via command line or in gradle.properties")

// The build number of the ArcGIS Maps SDK for Kotlin dependency.
// First look for the version number provided via command line (for CI builds), if not found,
// take the one defined in local.properties.
// CI builds pass -PbuildNumber=${BUILDNUM}
val sdkBuildNumber: String =
    providers.gradleProperty("buildNumber").orNull
        ?: localProperties.getProperty("sdkBuildNumber")
        ?: ""

// The Artifactory credentials for the ArcGIS Maps SDK for Kotlin repository.
// First look for the credentials provided via command line (for CI builds), if not found,
// take the one defined in local.properties.
// CI builds pass -PartifactoryURL=${ARTIFACTORY_URL} -PartifactoryUsername=${ARTIFACTORY_USER} -PartifactoryPassword=${ARTIFACTORY_PASSWORD}
val artifactoryUrl: String =
    providers.gradleProperty("artifactoryUrl").orNull
        ?: localProperties.getProperty("artifactoryUrl")
        ?: ""

val artifactoryUsername: String =
    providers.gradleProperty("artifactoryUsername").orNull
        ?: localProperties.getProperty("artifactoryUsername")
        ?: ""

val artifactoryPassword: String =
    providers.gradleProperty("artifactoryPassword").orNull
        ?: localProperties.getProperty("artifactoryPassword")
        ?: ""

dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    @Suppress("UnstableApiUsage")
    repositories {
        google()
        mavenCentral()
        maven {
            url = java.net.URI(
                "https://esri.jfrog.io/artifactory/arcgis"
            )
        }
        if (!artifactoryUrl.isBlank()) {
            maven {
                url = java.net.URI(artifactoryUrl)
                credentials {
                    username = artifactoryUsername
                    password = artifactoryPassword
                }
            }
        }
    }

    versionCatalogs {
        create("arcgis") {
            val versionAndBuild = if (finalBuild) {
                logger.warn(
                    "Requested release candidate for the SDK dependency $sdkVersionNumber"
                )
                sdkVersionNumber
            } else {
                if (sdkBuildNumber.isBlank()) {
                    logger.warn("Maps SDK dependency: $sdkVersionNumber")
                    sdkVersionNumber
                } else {
                    logger.warn("Maps SDK dependency: $sdkVersionNumber-$sdkBuildNumber")
                    "$sdkVersionNumber-$sdkBuildNumber"
                }
            }

            version("mapsSdk", versionAndBuild)
            library("mapsSdk", "com.esri", "arcgis-maps-kotlin").versionRef("mapsSdk")
            library("mapsSdkTestFixtures", "com.esri", "arcgis-maps-kotlin-test-fixtures")
                .versionRef("mapsSdk")
            val toolkitGroup = providers.gradleProperty("artifactoryGroupId").get()
            val toolkitBase = providers.gradleProperty("artifactoryArtifactBaseId").get()
            library("toolkitBom", toolkitGroup, "$toolkitBase-bom")
                .versionRef("mapsSdk")
        }
    }
}

rootProject.name = "arcgis-maps-sdk-kotlin-toolkit"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

fun includeProject(name: String, directory: File) {
    require(':' !in name) { "Expected a single project name for $directory, not '$name'" }
    val path = ":$name"
    val existing = findProject(path)
    require(existing == null) { "Project $path maps to both ${existing?.projectDir} and $directory" }
    include(path)
    project(path).projectDir = directory
}

fun moduleDirectories(parent: String, buildScript: String): List<File> {
    val directory = file(parent)
    val children = directory.listFiles() ?: error("Cannot list Gradle projects under $directory")
    return children.filter { it.resolve(buildScript).isFile }.sortedBy { it.name }
}

include(":bom", ":kdoc")
includeProject("microapps-lib", file("microapps/MicroappsLib"))

for (directory in moduleDirectories("toolkit", "build.gradle.kts")) {
    includeProject(directory.name, directory)
}

fun microappProjectName(directoryName: String): String {
    // vTest uses both the historical project path and its default APK basename.
    if (directoryName == "FeatureFormsApp") return "featureforms-app"
    // The starter preserves both FooApp and Fooapp as folder names for the same -app selector.
    val name = if (directoryName.first().isUpperCase() && directoryName.endsWith("app")) {
        directoryName.removeSuffix("app") + "App"
    } else directoryName
    return buildString {
        name.forEachIndexed { index, letter ->
            if (index > 0 && letter.isUpperCase()) {
                val previous = name[index - 1]
                val endsAcronym = previous.isUpperCase() && name.getOrNull(index + 1)?.isLowerCase() == true
                if (previous.isLowerCase() || previous.isDigit() || endsAcronym) append('-')
            }
            append(letter.lowercaseChar())
        }
    }
}

for (directory in moduleDirectories("microapps", "app/build.gradle.kts")) {
    includeProject(microappProjectName(directory.name), directory.resolve("app"))
}
