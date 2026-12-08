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

package com.arcgismaps.toolkit.mapviewlocationdisplayapp

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import com.arcgismaps.ApiKey
import com.arcgismaps.ArcGISEnvironment
import com.arcgismaps.toolkit.mapviewlocationdisplayapp.screens.MainScreen
import com.esri.microappslib.theme.MicroAppTheme

class MainActivity : ComponentActivity() {
    private var permissionState by mutableStateOf(LocationPermissionState.Pending)

    private val requestLocationPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionState = if (hasLocationPermission()) {
            LocationPermissionState.Granted
        } else {
            LocationPermissionState.Denied
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ArcGISEnvironment.apiKey = ApiKey.create(BuildConfig.API_KEY)
        permissionState = when {
            hasLocationPermission() -> LocationPermissionState.Granted
            savedInstanceState?.getBoolean(PERMISSION_DENIED) == true -> LocationPermissionState.Denied
            else -> LocationPermissionState.Pending
        }
        setContent {
            MicroAppTheme {
                MapViewLocationDisplayApp(
                    hasLocationPermission = permissionState == LocationPermissionState.Granted,
                    showPermissionDenied = permissionState == LocationPermissionState.Denied,
                    onRequestPermission = ::requestLocationPermission,
                    onOpenSettings = ::openAppSettings
                )
            }
        }

        if (savedInstanceState == null && permissionState == LocationPermissionState.Pending) {
            requestLocationPermission()
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasLocationPermission()) {
            permissionState = LocationPermissionState.Granted
        } else if (permissionState == LocationPermissionState.Granted) {
            permissionState = LocationPermissionState.Denied
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(PERMISSION_DENIED, permissionState == LocationPermissionState.Denied)
        super.onSaveInstanceState(outState)
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestLocationPermission() {
        requestLocationPermissions.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
    }

    private fun openAppSettings() {
        startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        )
    }

    private companion object {
        const val PERMISSION_DENIED = "permissionDenied"
    }
}

@Composable
fun MapViewLocationDisplayApp(
    hasLocationPermission: Boolean,
    showPermissionDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    MainScreen(hasLocationPermission, showPermissionDenied, onRequestPermission, onOpenSettings)
}

@Preview(showBackground = true)
@Composable
fun AppPreview() {
    MicroAppTheme {
        MapViewLocationDisplayApp(
            hasLocationPermission = true,
            showPermissionDenied = false,
            onRequestPermission = {},
            onOpenSettings = {}
        )
    }
}

private enum class LocationPermissionState {
    Pending,
    Granted,
    Denied
}
