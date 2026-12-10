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

package com.arcgismaps.toolkit.mapviewlocationdisplayapp.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arcgismaps.location.LocationDataSourceStatus
import com.arcgismaps.location.LocationDisplayAutoPanMode
import com.arcgismaps.mapping.ArcGISMap
import com.arcgismaps.mapping.BasemapStyle
import com.arcgismaps.mapping.view.LocationDisplay
import com.arcgismaps.toolkit.geoviewcompose.MapView
import com.arcgismaps.toolkit.geoviewcompose.rememberLocationDisplay
import com.arcgismaps.toolkit.mapviewlocationdisplayapp.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Displays a composable [com.arcgismaps.toolkit.geoviewcompose.MapView] with a [LocationDisplay] obtained
 * with [rememberLocationDisplay].
 * The location display can be started/stopped using a [Switch].
 * If the location display fails to start, an error card is displayed above the map.
 * An action button provides a choice of [LocationDisplayAutoPanMode] options. Upon selecting an
 * option, the auto pan mode of the location display is set.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    hasLocationPermission: Boolean,
    showPermissionDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val arcGISMap = remember { ArcGISMap(BasemapStyle.ArcGISImagery) }
    var checked by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var isLocationOperationInProgress by remember { mutableStateOf(false) }
    val locationDisplay = rememberLocationDisplay()
    fun startLocationDisplay() {
        errorMessage = ""
        isLocationOperationInProgress = true
        locationDisplay.start(scope) { result ->
            isLocationOperationInProgress = false
            checked = result.isSuccess
            result.onFailure { error ->
                errorMessage = error.message ?: "Failed to start location display"
            }
        }
    }

    LaunchedEffect(hasLocationPermission, locationDisplay) {
        if (hasLocationPermission) {
            errorMessage = ""
            isLocationOperationInProgress = true
            val result = locationDisplay.dataSource.start()
            isLocationOperationInProgress = false
            checked = result.isSuccess
            result.onFailure { error ->
                errorMessage = error.message ?: "Failed to start location display"
            }
        } else {
            isLocationOperationInProgress = true
            locationDisplay.dataSource.stop()
            isLocationOperationInProgress = false
            checked = false
            errorMessage = ""
        }
    }

    Scaffold(
        topBar = {
            var actionsExpanded by remember { mutableStateOf(false) }
            TopAppBar(
                title = {
                    Text("MapView Location Display App")
                },
                actions = {
                    Switch(
                        checked,
                        enabled = hasLocationPermission && !isLocationOperationInProgress,
                        onCheckedChange = {
                            if (locationDisplay.isStarted) {
                                isLocationOperationInProgress = true
                                locationDisplay.stop(scope) {
                                    isLocationOperationInProgress = false
                                    checked = false
                                }
                            } else {
                                startLocationDisplay()
                            }
                        }
                    )
                    IconButton(
                        onClick = {
                            actionsExpanded = !actionsExpanded
                        }) {
                        Icon(Icons.Default.MoreVert, "More")
                    }
                    AutoPanModeDropDownMenu(
                        locationDisplay = locationDisplay,
                        expanded = actionsExpanded,
                        onDismissRequest = {
                            actionsExpanded = false
                        }
                    )
                }
            )
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            if (showPermissionDenied) {
                LocationPermissionDenied(onRequestPermission, onOpenSettings)
            } else if (hasLocationPermission && errorMessage.isNotEmpty()) {
                val context = LocalContext.current
                LocationDisplayError(
                    errorMessage = errorMessage,
                    onRetry = ::startLocationDisplay,
                    onOpenLocationSettings = {
                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    }
                )
            }
            MapView(
                arcGISMap,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                locationDisplay = locationDisplay
            )
        }
    }
}

@Composable
internal fun LocationDisplayError(
    errorMessage: String,
    onRetry: () -> Unit,
    onOpenLocationSettings: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.location_unavailable))
            Text(
                errorMessage,
                modifier = Modifier.padding(vertical = 8.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(onClick = onOpenLocationSettings) {
                Text(stringResource(R.string.location_settings))
            }
            TextButton(onClick = onRetry) {
                Text(stringResource(R.string.location_retry))
            }
        }
    }
}

@Composable
private fun LocationPermissionDenied(onRequestPermission: () -> Unit, onOpenSettings: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.location_permission_title))
            Text(
                stringResource(R.string.location_permission_description),
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
            )
            Button(onClick = onRequestPermission) {
                Text(stringResource(R.string.location_permission_retry))
            }
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.location_permission_settings))
            }
        }
    }
}

/**
 * A drop down menu providing auto pan options for [locationDisplay].
 */
@Composable
fun AutoPanModeDropDownMenu(
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    onDismissRequest: (() -> Unit) = {},
    locationDisplay: LocationDisplay
) {
    val items = remember {
        listOf(
            LocationDisplayAutoPanMode.Off,
            LocationDisplayAutoPanMode.CompassNavigation,
            LocationDisplayAutoPanMode.Navigation,
            LocationDisplayAutoPanMode.Recenter
        )
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier
    ) {
        items.forEach {
            DropdownMenuItem(
                text = {
                    Text(text = it.label)
                },
                onClick = { 
                    locationDisplay.setAutoPanMode(it)
                    onDismissRequest()
                })
        }
    }
}

/**
 * Extension property on [LocationDisplay] to check its started status.
 */
private val LocationDisplay.isStarted: Boolean
    get() = dataSource.status.value == LocationDataSourceStatus.Started

/**
 * Extension function on [LocationDisplay] to start [this].
 * [onCompletion] is called when starting has completed.
 */
private fun LocationDisplay.start(
    scope: CoroutineScope,
    onCompletion: ((Result<Unit>) -> Unit)? = null
) {
    scope.launch {
        dataSource.start().let { result ->
            onCompletion?.let {
                it.invoke(result)
            }
        }
    }
}

/**
 * Extension function on [LocationDisplay] to stop [this].
 */
private fun LocationDisplay.stop(
    scope: CoroutineScope,
    onCompletion: (() -> Unit)? = null
) {
    scope.launch {
        dataSource.stop()
        onCompletion?.invoke()
    }
}

/**
 * A label string for a [LocationDisplayAutoPanMode].
 */
private val LocationDisplayAutoPanMode.label: String
    get() = when (this) {
        LocationDisplayAutoPanMode.Off -> "Off"
        LocationDisplayAutoPanMode.Navigation -> "Navigation"
        LocationDisplayAutoPanMode.Recenter -> "Recenter"
        LocationDisplayAutoPanMode.CompassNavigation -> "Compass Navigation"
    }
