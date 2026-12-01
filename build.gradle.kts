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

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.arcgismaps.kotlin.root.convention)
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.binary.compatibility.validator) apply false
    alias(libs.plugins.gradle.secrets) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.dokka) apply false
    alias(libs.plugins.gmazzo.test.aggregation)
    alias(libs.plugins.compose.compiler) apply false
}

buildscript {
    val localProperties = java.util.Properties().apply {
        val localPropertiesFile = file("local.properties")
        if (localPropertiesFile.exists()) {
            load(localPropertiesFile.inputStream())
        }
    }
    // Find these in properties passed through command line or read from local.properties and
    // set them as project properties
    val artifactoryUrl = providers.gradleProperty("artifactoryUrl").orNull
        ?: localProperties.getProperty("artifactoryUrl")
        ?: "https://esri.jfrog.io/artifactory/arcgis"
    val artifactoryUsername = providers.gradleProperty("artifactoryUsername").orNull
        ?: localProperties.getProperty("artifactoryUsername")
        ?: ""
    val artifactoryPassword = providers.gradleProperty("artifactoryPassword").orNull
        ?: localProperties.getProperty("artifactoryPassword")
        ?: ""

    val sdkVersionNumber = providers.gradleProperty("versionNumber").orNull
        ?: providers.gradleProperty("sdkVersionNumber").orNull
        ?: localProperties.getProperty("sdkVersionNumber")
        ?: error("Set versionNumber or sdkVersionNumber for the ArcGIS Maps SDK dependency")

    val sdkBuildNumber = providers.gradleProperty("buildNumber").orNull
        ?: localProperties.getProperty("sdkBuildNumber")
        ?: ""

    project.extra.set("artifactoryUrl", artifactoryUrl)
    project.extra.set("artifactoryUsername", artifactoryUsername)
    project.extra.set("artifactoryPassword", artifactoryPassword)
    project.extra.set("sdkVersionNumber", sdkVersionNumber)
    project.extra.set("sdkBuildNumber", sdkBuildNumber)

    val finalBuild: Boolean = (project.findProperty("finalBuild") as String?)
        ?.toBoolean()
        ?: false

    if (finalBuild) {
        check(project.hasProperty("versionNumber"))
        project.logger.info("release candidate build requested version ${project.findProperty("versionNumber")}")
    } else if (!project.hasProperty("versionNumber") && !project.hasProperty("buildNum")) {
        // both version number and build number must be set
        java.util.Properties().run {
            try {
                File(project.projectDir, "../buildnum/buildnum.txt")
                    .reader()
                    .use {
                        load(it)
                    }
                getProperty("BUILDVER")?.let {
                    project.extra.set("versionNumber", it)
                }
                getProperty("BUILDNUM")?.let {
                    project.extra.set("buildNumber", it)
                }
                check(project.hasProperty("versionNumber"))
                check(project.hasProperty("buildNumber"))
                project.logger.info(
                    "version and build number set from buildnum.txt to " +
                        "${project.findProperty("versionNumber")}-${project.findProperty("buildNumber")}"
                )
            } catch (_: Throwable) {
                // The buildnum file is not there. ignore it and log a warning.
                project.logger.warn("the buildnum.txt file is missing or not readable")
                project.extra.set("versionNumber", "0.0.0")
                project.extra.set("buildNumber", "SNAPSHOT")
            }
        }
    }
}

// Path to the centralized folder in root directory where test reports for connected tests end up
extra.set("connectedTestReportsPath", "${rootDir}/connectedTestReports")

/**
 * Configures the [gmazzo test aggregation plugin](https://github.com/gmazzo/gradle-android-test-aggregation-plugin)
 * with all local tests to be aggregated into a single test report.
 * Note: This works only for local tests, not for connected tests.
 * To run aggregated local tests, run the following at the root folder of the project:
 * ```
 * ./gradlew testAggregatedReport --continue
 * ```
 * Test report to be found under `arcgis-maps-sdk-kotlin-toolkit/build/reports`.
 */
testAggregation {
    getModulesExcept(
        "bom",
        "kdoc",
        "template",
        "microapps-lib",
    ).forEach {
        this.modules.include(project(":$it"))
    }
}

/**
 * Returns all modules in this project, except the ones specified by [modulesToExclude].
 */
fun getModulesExcept(vararg modulesToExclude: String): List<String> =
    with(File("$rootDir/settings.gradle.kts")) {
        readLines()
            .filter { it.startsWith("include") }
            .map {
                it.removePrefix("include(\":").removeSuffix("\")")
            }
            .filter { !modulesToExclude.contains(it) } // exclude specified modules
    }
