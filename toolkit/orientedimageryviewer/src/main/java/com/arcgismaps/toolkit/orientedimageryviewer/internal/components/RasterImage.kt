/*
 * Copyright 2026 Esri
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.arcgismaps.toolkit.orientedimageryviewer.internal.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.arcgismaps.geometry.Envelope
import com.arcgismaps.geometry.GeometryEngine
import com.arcgismaps.geometry.Point
import com.arcgismaps.geometry.Polygon
import com.arcgismaps.geometry.SpatialReference
import com.arcgismaps.mapping.ArcGISMap
import com.arcgismaps.mapping.Basemap
import com.arcgismaps.mapping.Viewpoint
import com.arcgismaps.mapping.layers.RasterLayer
import com.arcgismaps.mapping.layers.orientedimagery.OrientedImage
import com.arcgismaps.mapping.view.BackgroundGrid
import com.arcgismaps.mapping.view.DoubleXY
import com.arcgismaps.mapping.view.Graphic
import com.arcgismaps.mapping.view.GraphicsOverlay
import com.arcgismaps.mapping.view.MapViewInteractionOptions
import com.arcgismaps.toolkit.orientedimageryviewer.OrientedImageryViewerState
import com.arcgismaps.toolkit.orientedimageryviewer.R
import com.arcgismaps.toolkit.geoviewcompose.MapView
import com.arcgismaps.toolkit.geoviewcompose.MapViewProxy
import com.arcgismaps.toolkit.geoviewcompose.ViewpointPersistence
import com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.ImageInfoButton
import com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.MessageScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.awaitCancellation

/**
 * RasterImage is a small, secondary [MapView] which displays an oriented image in image space.
 *
 * [MapView] is used intentionally because image formats such as TIFF and other less common formats
 * are not supported natively by commonly-used Compose image components such as AsyncImage. Rendering
 * the image as a RasterLayer allows the Maps SDK to handle rendering and georeferencing consistently.
 *
 * Note: Converting TIFFs to Bitmaps with a third-party decoder would bypass raster-specific
 * capabilities such as overviews/pyramids and typically only exposes the first page of a
 * multipage TIFF. Using RasterLayer preserves the full raster rendering and georeferencing capabilities.
 *
 * @param viewerState the [OrientedImageryViewerState] which contains the active oriented image and its associated data
 * @param modifier the modifier to apply
 */
@Composable
internal fun RasterImage(
    viewerState: OrientedImageryViewerState,
    modifier: Modifier = Modifier,
    graphicsOverlay: GraphicsOverlay = remember { GraphicsOverlay() },
    pageImage: OrientedImage? = null,
    isActive: Boolean = true,
    onPopup: (() -> Unit)? = null,
    onError: (String) -> Unit = {}
) {
    val viewerUiState = viewerState.uiState
    val imageRevision = viewerUiState.activeImageRevision
    val active by rememberUpdatedState(isActive)
    val reportError by rememberUpdatedState(onError)
    fun isCurrent() = active && viewerState.uiState.activeImageRevision == imageRevision
    val loadFailedMessage = stringResource(R.string.image_load_failed)
    val framingFailedMessage = stringResource(R.string.image_framing_failed)
    val referenceFailedMessage = stringResource(R.string.image_reference_location_failed)
    val coroutineScope = key(viewerState, imageRevision) { rememberCoroutineScope() }

    val proxy = remember {
        MapViewProxy()
    }

    val referenceOverlay = remember { GraphicsOverlay() }
    val graphicOverlays = remember(graphicsOverlay, referenceOverlay) {
        listOf(graphicsOverlay, referenceOverlay)
    }

    val orientedImage = pageImage
        ?: viewerState.searchResultImages.getOrNull(viewerUiState.selectedResultIndex)
        ?: return
    var rasterResult by remember(orientedImage) { mutableStateOf<Result<RasterLayer>?>(null) }
    LaunchedEffect(orientedImage) {
        try {
            val raster = orientedImage.createImageSpaceRaster().getOrThrow()
            ensureActive()
            rasterResult = Result.success(RasterLayer(raster))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ensureActive()
            rasterResult = Result.failure(error)
        }
    }
    val rasterLayer = rasterResult?.getOrElse { error ->
        if (error is CancellationException) throw error
        MessageScreen(modifier = modifier.fillMaxSize(), message = loadFailedMessage)
        return
    } ?: run {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    var isLoaded by remember(rasterLayer) { mutableStateOf(false) }
    var loadFailed by remember(rasterLayer) { mutableStateOf(false) }
    var isFramed by remember(rasterLayer) { mutableStateOf(false) }

    val footprintUpdater = remember(viewerState, rasterLayer, imageRevision) {
        RasterFootprintUpdater(
            canUpdate = {
                val state = viewerState.uiState
                isCurrent() && state.activeImageInfo != null && state.isActiveFootprintVisible
            },
            pixelCorners = { computePixelCorners(it, rasterLayer) },
            updateFootprint = viewerState::updateFootprints
        )
    }
    val backgroundGrid = remember { BackgroundGrid().apply { isVisible = false } }
    val interactionOptions = remember { MapViewInteractionOptions(isEnabled = true) }

    val arcGISMap = remember(rasterLayer) {
        ArcGISMap(Basemap(rasterLayer))
    }

    DisposableEffect(viewerState, rasterLayer, imageRevision, isActive, isLoaded) {
        val toRasterPoint: (DoubleXY) -> Point? = { imagePoint ->
            computeRasterPoint(imagePoint, rasterLayer)
        }
        if (isCurrent() && isLoaded) viewerState.registerMarkerOverlayInImage(graphicsOverlay, toRasterPoint)
        onDispose {
            viewerState.unregisterMarkerOverlayInImage(toRasterPoint)
        }
    }

    Box(modifier = modifier) {
        MapView(
            modifier = Modifier.fillMaxSize(),
            arcGISMap = arcGISMap,
            mapViewProxy = proxy,
            graphicsOverlays = graphicOverlays,
            isAttributionBarVisible = false,
            // Each raster is framed explicitly; persisting every SDK viewpoint event is unnecessary.
            viewpointPersistence = ViewpointPersistence.None,
            backgroundGrid = backgroundGrid,
            mapViewInteractionOptions = interactionOptions,
            onSingleTapConfirmed = onTap@{ event ->
                if (!viewerState.isMarkingLocation || !isCurrent()) return@onTap
                val rasterPoint = event.mapPoint ?: return@onTap
                val imagePoint = computeImagePoint(rasterPoint, rasterLayer) ?: return@onTap
                coroutineScope.launch {
                    if (!isCurrent()) return@launch
                    viewerState.addMarkerToRasterImage(
                        imagePoint,
                        rasterPoint,
                        graphicsOverlay
                    )
                }
            },
            onViewpointChangedForBoundingGeometry = footprintUpdater::onViewpointChanged
        )
        if (loadFailed) {
            MessageScreen(modifier = Modifier.fillMaxSize(), message = loadFailedMessage)
        } else if (!isLoaded) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
        if (isCurrent() && onPopup != null) {
            ImageInfoButton(
                onClick = { if (isCurrent()) onPopup() },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            )
        }
    }

    val sequentialNavigation = viewerState.supportsSequentialNavigation && viewerUiState.isSequentialNavigationEnabled
    val inputLocationData = viewerUiState.inputLocationData.takeUnless { sequentialNavigation }
    val searchPointMarkerSymbol = viewerState.appearance.searchPointMarkerSymbol
    // Frame every page independently, including an incoming/outgoing page during pager animation.
    LaunchedEffect(rasterLayer) {
        try {
            rasterLayer.load().getOrThrow()
            ensureActive()
            isLoaded = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ensureActive()
            loadFailed = true
            return@LaunchedEffect
        }
        try {
            rasterLayer.fullExtent?.let { proxy.setViewpointGeometry(it).getOrThrow() }
            ensureActive()
            isFramed = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ensureActive()
            if (isCurrent()) reportError(framingFailedMessage)
        }
    }
    LaunchedEffect(footprintUpdater, isFramed, isActive, viewerUiState.isActiveFootprintVisible) {
        if (!isFramed) return@LaunchedEffect
        // The SDK footprint initially represents the whole image. Do not regenerate it when
        // framing only adds padding around the raster. Replay the latest viewport on activation
        // or when visibility is restored, even if MapView emits no new viewpoint event.
        val fullImageCorners = rasterLayer.fullExtent?.let {
            computePixelCorners(Viewpoint(it), rasterLayer)
        }
        footprintUpdater.onImageFramed(fullImageCorners)
    }
    LaunchedEffect(viewerState, rasterLayer, imageRevision, isActive, isLoaded, sequentialNavigation, inputLocationData, searchPointMarkerSymbol) {
        if (!isCurrent() || !isLoaded || sequentialNavigation) return@LaunchedEffect
        var referenceGraphic: Graphic? = null
        try {
            val location = inputLocationData?.toPoint() ?: return@LaunchedEffect
            val imagePoint = viewerState.locationToImage(location)?.getOrThrow() ?: return@LaunchedEffect
            ensureActive()
            if (!isCurrent()) return@LaunchedEffect
            val rasterPoint = computeRasterPoint(imagePoint, rasterLayer) ?: return@LaunchedEffect
            referenceGraphic = Graphic(
                geometry = rasterPoint,
                symbol = searchPointMarkerSymbol
            ).also { referenceOverlay.graphics.add(it) }
            // Keep ownership until this image/effect is replaced or disposed.
            awaitCancellation()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ensureActive()
            if (isCurrent()) reportError(referenceFailedMessage)
        } finally {
            referenceGraphic?.let { referenceOverlay.graphics.remove(it) }
        }
    }
}

internal fun computeImageCenter(rasterLayer: RasterLayer): DoubleXY? {
    val rasterInfo = runCatching { rasterLayer.raster?.rasterInfo }.getOrNull() ?: return null
    val centerPoint = rasterInfo.extent?.center ?: return null
    return computeImagePoint(centerPoint, rasterLayer)
}

internal fun computeRasterPoint(imagePoint: DoubleXY, rasterLayer: RasterLayer): Point? {
    val transform = rasterTransform(rasterLayer) ?: return null
    if (!imagePoint.x.isFinite() || !imagePoint.y.isFinite()) return null
    val x = transform.extent.xMin + imagePoint.x * transform.cellSizeX
    val y = transform.extent.yMax - imagePoint.y * transform.cellSizeY
    if (!transform.contains(x, y)) return null
    return Point(x, y, rasterLayer.spatialReference)
}

internal fun computeImagePoint(rasterPoint: Point, rasterLayer: RasterLayer): DoubleXY? {
    val transform = rasterTransform(rasterLayer) ?: return null
    val sourceReference = rasterPoint.spatialReference
    val targetReference = rasterLayer.spatialReference
    val point = when {
        sourceReference == targetReference -> rasterPoint
        targetReference == null -> {
            // An unreferenced raster has no spatial reference, but MapView assigns its taps
            // a local, unit-only reference. These are already raster-display coordinates;
            // there is no geographic projection to perform. Do not accept geographic or
            // projected coordinates as though they belonged to this local image space.
            if (sourceReference != null &&
                (sourceReference.isGeographic || sourceReference.isProjected)
            ) return null
            rasterPoint
        }

        sourceReference == null -> return null
        else -> GeometryEngine.projectOrNull(rasterPoint, targetReference) ?: return null
    }
    return transform.toImagePoint(point)
}

private data class RasterTransform(val extent: Envelope, val cellSizeX: Double, val cellSizeY: Double) {
    fun contains(x: Double, y: Double): Boolean = x.isFinite() && y.isFinite() &&
            x in extent.xMin..extent.xMax && y in extent.yMin..extent.yMax

    fun toImagePoint(point: Point): DoubleXY? {
        if (!contains(point.x, point.y)) return null
        val x = (point.x - extent.xMin) / cellSizeX
        val y = (extent.yMax - point.y) / cellSizeY
        return if (x.isFinite() && y.isFinite()) DoubleXY(x, y) else null
    }
}

private fun rasterTransform(rasterLayer: RasterLayer): RasterTransform? {
    val rasterInfo = runCatching { rasterLayer.raster?.rasterInfo }.getOrNull() ?: return null
    val extent = rasterInfo.extent ?: return null
    val cellSizeX = rasterInfo.cellSizeX
    val cellSizeY = rasterInfo.cellSizeY
    if (!cellSizeX.isFinite() || !cellSizeY.isFinite() || cellSizeX <= 0.0 || cellSizeY <= 0.0 ||
        !extent.xMin.isFinite() || !extent.xMax.isFinite() ||
        !extent.yMin.isFinite() || !extent.yMax.isFinite() || extent.isEmpty
    ) return null
    return RasterTransform(extent, cellSizeX, cellSizeY)
}


private fun computeVisiblePolygon(viewpoint: Viewpoint, spatialReference: SpatialReference?): Polygon? {
    val viewportExtent = viewpoint.targetGeometry.extent
    val sourceReference = viewportExtent.spatialReference
    val extent = if (spatialReference == null && sourceReference != null) {
        if (sourceReference.isGeographic || sourceReference.isProjected) return null
        // MapView gives unreferenced images a local, unit-only viewport reference.
        // Preserve these image-space coordinates, but remove the reference so both
        // polygons have compatible references when intersecting below.
        Envelope(viewportExtent.xMin, viewportExtent.yMin, viewportExtent.xMax, viewportExtent.yMax)
    } else {
        viewportExtent
    }
    val rotation = viewpoint.rotation.takeIf { it.isFinite() } ?: 0.0
    val center = Point(extent.center.x, extent.center.y, extent.spatialReference)
    val polygon = GeometryEngine.rotate(extent.toPolygon(), rotation, center) as? Polygon ?: return null
    if (polygon.spatialReference == spatialReference) return polygon
    if (polygon.spatialReference == null || spatialReference == null) return null
    // Binary geometry operations require equivalent vertical references, even for XY-only
    // geometries. Project the rotated viewport rather than relabeling its coordinates.
    return GeometryEngine.projectOrNull(polygon, spatialReference)?.takeUnless { it.isEmpty }
}

internal fun computePixelCorners(viewpoint: Viewpoint, rasterLayer: RasterLayer): List<DoubleXY>? {
    val imageExtent = rasterLayer.fullExtent ?: return null
    val transform = rasterTransform(rasterLayer) ?: return null

    if (!rasterLayer.isVisible) {
        return null
    }

    val visiblePolygon = computeVisiblePolygon(viewpoint, imageExtent.spatialReference) ?: return null
    val imagePolygon = imageExtent.toPolygon()
    val intersectionPolygon = GeometryEngine.intersectionOrNull(
        geometry1 = visiblePolygon,
        geometry2 = imagePolygon
    ) as? Polygon ?: return null

    if (intersectionPolygon.isEmpty) {
        return null
    }

    val pixelPoints = intersectionPolygon.parts
        .flatMap { part -> part.points }
        .map { point ->
            if (!point.x.isFinite() || !point.y.isFinite()) return null
            // Intersection has already clipped the polygon. Geometry-engine precision can leave
            // edge vertices slightly outside the extent; do not apply this clamping to taps.
            val clippedPoint = Point(
                point.x.coerceIn(transform.extent.xMin, transform.extent.xMax),
                point.y.coerceIn(transform.extent.yMin, transform.extent.yMax)
            )
            transform.toImagePoint(clippedPoint) ?: return null
        }

    return pixelPoints.toOrderedCornerRing()
}

private fun List<DoubleXY>.toOrderedCornerRing(): List<DoubleXY>? {
    if (isEmpty()) {
        return null
    }

    val uniquePoints = distinctBy { point -> point.x to point.y }
    val topLeft = uniquePoints.minBy { point -> point.x + point.y }
    val topRight = uniquePoints.maxBy { point -> point.x - point.y }
    val bottomRight = uniquePoints.maxBy { point -> point.x + point.y }
    val bottomLeft = uniquePoints.minBy { point -> point.x - point.y }

    return listOf(topLeft, topRight, bottomRight, bottomLeft, topLeft)
}

private fun Envelope.toPolygon(): Polygon {
    val spatialReference = spatialReference
    return Polygon(
        points = listOf(
            Point(xMin, yMin, spatialReference),
            Point(xMax, yMin, spatialReference),
            Point(xMax, yMax, spatialReference),
            Point(xMin, yMax, spatialReference),
            Point(xMin, yMin, spatialReference)
        ),
        spatialReference = spatialReference
    )
}
