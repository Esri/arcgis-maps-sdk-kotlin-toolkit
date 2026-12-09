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

import org.gradle.api.Project
import org.gradle.api.provider.Provider

/**
 * Provides the Toolkit's SDK, documentation, and publication versions.
 */
object VersionProvider {

    /**
     * Version configuration for toolkit artifacts
     */
    data class VersionConfig(
        val version: String,
        val buildNumber: String?,
        val isFinalBuild: Boolean
    ) {
        /**
         * Returns the full version string for artifact publication
         */
        val artifactVersion: String
            get() = if (isFinalBuild || buildNumber.isNullOrBlank()) {
                version
            } else {
                "$version-$buildNumber"
            }
    }

    private fun resolveSdkDependencyVersionNumber(rootProject: Project): String {
        rootProject.getExtraProperty("sdkVersionNumber")
            ?.takeIf { it.toString().isNotBlank() }
            ?.let { return it.toString() }
        return rootProject.arcgis.findVersion("mapsSdk")
            .get()
            .requiredVersion
    }

    private fun resolvePublicationVersionNumber(rootProject: Project): String =
        rootProject.getExtraProperty("versionNumber")
            ?.takeIf { it.toString().isNotBlank() }
            ?.toString()
            ?: resolveSdkDependencyVersionNumber(rootProject)

    private fun resolvePublicationBuildNumber(rootProject: Project): String? {
        rootProject.getExtraProperty("buildNumber")
            ?.takeIf { it.toString().isNotBlank() }
            ?.let { return it.toString() }
        rootProject.getExtraProperty("sdkBuildNumber")
            ?.takeIf { it.toString().isNotBlank() }
            ?.let { return it.toString() }
        return null
    }

    private fun createPublicationVersionConfig(rootProject: Project): VersionConfig {
        // Check if this is a final build
        val finalBuild = rootProject.providers
            .gradleProperty("finalBuild")
            .orNull?.toBoolean() ?: false

        // Version resolution
        val versionNumber = resolvePublicationVersionNumber(rootProject)
        val buildNumber = if (!finalBuild) resolvePublicationBuildNumber(rootProject) else null
        require(finalBuild || !buildNumber.isNullOrBlank()) {
            "A non-final Toolkit publication requires a non-blank build number."
        }

        return VersionConfig(
            version = versionNumber,
            buildNumber = buildNumber,
            isFinalBuild = finalBuild
        )
    }

    /**
     * Provides the version used to resolve the ArcGIS Maps SDK dependency.
     */
    fun sdkDependencyVersionProvider(project: Project): Provider<String> {
        val rootProject = project.rootProject
        return rootProject.providers.provider {
            resolveSdkDependencyVersionNumber(rootProject)
        }
    }

    /**
     * Provides the version displayed by KDoc, preferring `versionNumber` and falling back to
     * the ArcGIS Maps SDK dependency version.
     */
    fun kdocVersionProvider(project: Project): Provider<String> {
        val rootProject = project.rootProject
        val sdkDependencyVersion = sdkDependencyVersionProvider(project)
        return rootProject.providers.provider {
            rootProject.providers.gradleProperty("versionNumber").orNull
                ?.takeIf(String::isNotBlank)
                ?: rootProject.getExtraProperty("versionNumber")
                    ?.toString()
                    ?.takeIf(String::isNotBlank)
                ?: sdkDependencyVersion.get()
        }
    }

    /**
     * Provides the publication version, including the internal build number for non-final builds.
     */
    fun toolkitPublicationVersionProvider(project: Project): Provider<String> {
        val rootProject = project.rootProject
        return rootProject.providers.provider {
            createPublicationVersionConfig(rootProject).artifactVersion
        }
    }
}
