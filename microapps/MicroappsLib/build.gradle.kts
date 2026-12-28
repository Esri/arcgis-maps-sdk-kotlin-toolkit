import com.arcgismaps.kotlin.toolkit.build_logic.convention.VaultTokenProvider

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

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.convention.plugin)
}

val vaultTokenProvider = providers.of(VaultTokenProvider::class) {}

android {
    namespace = "com.esri.microappslib"
    compileSdk = libs.versions.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.compileSdkMinor.get().toIntOrNull()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()

        val vaultToken = vaultTokenProvider.get().trim()
        if (vaultToken.isEmpty()) {
            // do not change the structure of the build config object
            // even if the vault token is unusable
            logger.warn("vault token not provided")
        }

        buildConfigField("String", "vaultToken", "\"${vaultToken}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }

    testOptions {
        targetSdk = libs.versions.compileSdk.get().toInt()
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.startup.runtime)
    implementation(arcgis.mapsSdk)
    implementation(libs.bundles.composeCore)
    implementation(libs.bundles.core)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.bundles.unitTest)
    debugApi(libs.androidx.compose.ui.test)
    debugImplementation(libs.androidx.compose.ui.test.accessibility)
    debugImplementation(libs.bundles.debug)
}
