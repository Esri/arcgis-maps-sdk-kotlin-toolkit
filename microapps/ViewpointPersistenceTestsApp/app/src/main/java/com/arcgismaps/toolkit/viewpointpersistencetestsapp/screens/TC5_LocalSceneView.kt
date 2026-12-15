package com.arcgismaps.toolkit.viewpointpersistencetestsapp.screens

import android.util.Log
import com.arcgismaps.mapping.view.SceneViewingMode
import com.arcgismaps.toolkit.geoviewcompose.LocalSceneView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.arcgismaps.geometry.SpatialReference
import com.arcgismaps.mapping.ArcGISScene
import com.arcgismaps.mapping.BasemapStyle
import com.arcgismaps.mapping.Viewpoint
import com.arcgismaps.mapping.view.Camera
import com.arcgismaps.toolkit.geoviewcompose.LocalSceneViewProxy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TC5LocalSceneView() {
    val proxy = remember { LocalSceneViewProxy() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var centerViewpoint by remember { mutableStateOf<Viewpoint?>(null) }
    var criticalError by remember { mutableStateOf<Throwable?>(null) }
    var fixedSceneSize by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "TC5: LocalSceneView") },
                actions = {
                    TextButton(onClick = { fixedSceneSize = !fixedSceneSize }) {
                        Text(if (fixedSceneSize) "Flexible size" else "Fixed size")
                    }
                    IconButton(onClick = {
                        proxy.setViewpointCamera(
                            Camera(
                                locationPoint = Point(-13126683.0, 4003600.0, 20000.0, SpatialReference.webMercator()),
                                heading = 25.0,
                                pitch = 45.0,
                                roll = 10.0
                            )
                        )
                    }) {
                        Icon(Icons.Default.Place, contentDescription = "Set test camera")
                    }
                }
            )
        }
    ) {
        Box(modifier = Modifier.padding(it).fillMaxSize()) {
            Box(modifier = if (fixedSceneSize) Modifier.align(Alignment.Center).size(180.dp) else Modifier.matchParentSize()) {
                LocalSceneView(
                    scene = remember { ArcGISScene(SceneViewingMode.Local, BasemapStyle.ArcGISTopographic) },
                    modifier = Modifier.matchParentSize(),
                    localSceneViewProxy = proxy,
                    onCurrentViewpointCameraChanged = { camera = it },
                    onViewpointChangedForCenterAndScale = { centerViewpoint = it },
                    onGeoModelErrorChanged = { error ->
                        if (error != null) Log.e("TC5LocalSceneView", "Local scene error", error)
                    },
                    onCriticalErrorChanged = { error ->
                        criticalError = error
                        if (error != null) Log.e("TC5LocalSceneView", "Local scene critical error", error)
                    }
                )
                SceneCameraComparisonRegion(camera, Modifier.align(Alignment.Center))
                val center = centerViewpoint?.targetGeometry as? Point
                val viewpointData = if (center != null) {
                    "center-scale:${center.x},${center.y},${centerViewpoint?.targetScale},${center.spatialReference?.wkid}"
                } else {
                    "center-scale:pending"
                }
                Box(
                    modifier = Modifier.align(Alignment.Center)
                        .sizeIn(maxWidth = 160.dp, maxHeight = 160.dp)
                        .fillMaxSize()
                        .semantics {
                            testTagsAsResourceId = true
                            contentDescription = viewpointData
                        }
                        .testTag("local-scene-center-scale")
                )
            }
            criticalError?.let { error ->
                Text(text = "Local scene error: ${error.message}", modifier = Modifier.align(Alignment.TopCenter))
            }
        }
    }
}