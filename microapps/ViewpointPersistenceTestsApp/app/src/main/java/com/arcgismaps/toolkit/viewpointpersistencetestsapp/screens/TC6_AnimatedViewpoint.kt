package com.arcgismaps.toolkit.viewpointpersistencetestsapp.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.arcgismaps.geometry.Point
import com.arcgismaps.mapping.Viewpoint
import com.arcgismaps.toolkit.geoviewcompose.MapViewProxy
import com.arcgismaps.toolkit.geoviewcompose.ViewpointPersistence
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TC6AnimatedViewpoint() {
    val mapViewProxy = remember { MapViewProxy() }
    val coroutineScope = rememberCoroutineScope()
    var currentViewpoint by remember { mutableStateOf<Viewpoint?>(null) }
    var isNavigating by remember { mutableStateOf(false) }
    var idleStable by remember { mutableStateOf(false) }
    LaunchedEffect(isNavigating) {
        idleStable = false
        if (!isNavigating) {
            delay(3000)
            idleStable = true
        }
    }
    val snapshot = rememberSaveable(
        saver = Saver<String, String>(
            save = {
                val viewpoint = currentViewpoint
                val center = viewpoint?.targetGeometry as? Point
                if (viewpoint != null && center != null) {
                    "snapshot:${center.x},${center.y},${viewpoint.targetScale}," +
                        "${center.spatialReference?.wkid},$isNavigating"
                } else {
                    "snapshot:pending"
                }
            },
            restore = { it }
        )
    ) { "snapshot:pending" }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "TC6: Animated Viewpoint") },
                actions = {
                    IconButton(onClick = {
                        coroutineScope.launch {
                            mapViewProxy.setViewpointAnimated(
                                Viewpoint(43.5, 13.5, 20000000.0), 30.0.seconds
                            )
                        }
                    }
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Animate to initial viewpoint"
                        )
                    }
                }
            )
        },
    ) {
        var viewpointPersistence: ViewpointPersistence by rememberSaveable {
            mutableStateOf(
                ViewpointPersistence.ByCenterAndScale()
            )
        }
        Box(modifier = Modifier.padding(it)) {
            MapViewWithConfigurablePersistence(
                viewpointPersistence = viewpointPersistence,
                onViewpointPersistenceSelected = { viewpointPersistence = it },
                mapViewProxy = mapViewProxy,
                showComparisonRegion = true,
                onCenterAndScaleChanged = { currentViewpoint = it },
                onNavigationChanged = { isNavigating = it }
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(1.dp)
                    .semantics {
                        testTagsAsResourceId = true
                        contentDescription = "animation:${when {
                            isNavigating -> "running"
                            idleStable -> "idle-stable"
                            else -> "idle"
                        }}"
                    }
                    .testTag("animation-status")
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(1.dp)
                    .semantics {
                        testTagsAsResourceId = true
                        contentDescription = snapshot
                    }
                    .testTag("animation-snapshot")
            )
        }
    }
}