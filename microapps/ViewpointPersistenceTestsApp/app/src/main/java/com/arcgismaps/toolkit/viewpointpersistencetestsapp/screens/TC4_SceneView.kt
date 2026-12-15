package com.arcgismaps.toolkit.viewpointpersistencetestsapp.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.arcgismaps.mapping.ArcGISScene
import com.arcgismaps.mapping.BasemapStyle
import com.arcgismaps.mapping.view.Camera
import com.arcgismaps.toolkit.geoviewcompose.SceneView
import com.arcgismaps.toolkit.geoviewcompose.SceneViewProxy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TC4SceneView() {
    val proxy = remember { SceneViewProxy() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "TC4: Single SceneView") },
                actions = {
                    IconButton(onClick = { proxy.setViewpointCamera(testSceneCamera()) }) {
                        Icon(Icons.Default.Place, contentDescription = "Set test camera")
                    }
                }
            )
        }
    ) {
        Box(modifier = Modifier.padding(it).fillMaxSize()) {
            SceneView(
                arcGISScene = remember { ArcGISScene(BasemapStyle.ArcGISTopographic) },
                modifier = Modifier.matchParentSize(),
                sceneViewProxy = proxy,
                onCurrentViewpointCameraChanged = { camera = it }
            )
            SceneCameraComparisonRegion(camera, Modifier.align(Alignment.Center))
        }
    }
}

internal fun testSceneCamera() = Camera(
    latitude = 33.8121,
    longitude = -117.9190,
    altitude = 20000.0,
    heading = 25.0,
    pitch = 45.0,
    roll = 10.0
)

@Composable
internal fun SceneCameraComparisonRegion(camera: Camera?, modifier: Modifier = Modifier) {
    val cameraData = camera?.let {
        "camera:${it.location.x},${it.location.y},${it.location.z}," +
            "${it.heading},${it.pitch},${it.roll},${it.location.spatialReference?.wkid}"
    } ?: "camera:pending"
    Box(
        modifier = modifier
            .sizeIn(maxWidth = 160.dp, maxHeight = 160.dp)
            .fillMaxSize()
            .semantics {
                testTagsAsResourceId = true
                contentDescription = cameraData
            }
            .testTag("scene-camera-comparison")
    )
}