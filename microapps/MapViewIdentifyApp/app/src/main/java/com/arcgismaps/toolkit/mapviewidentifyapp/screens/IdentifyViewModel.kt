package com.arcgismaps.toolkit.mapviewidentifyapp.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arcgismaps.data.Feature
import com.arcgismaps.mapping.ArcGISMap
import com.arcgismaps.mapping.BasemapStyle
import com.arcgismaps.mapping.PortalItem
import com.arcgismaps.mapping.Viewpoint
import com.arcgismaps.mapping.layers.FeatureLayer
import com.arcgismaps.mapping.view.SingleTapConfirmedEvent
import com.arcgismaps.portal.Portal
import com.arcgismaps.toolkit.geoviewcompose.MapViewProxy
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/**
 * Holds state and business logic for the identify app's [MainScreen].
 *
 * @since 200.4.0
 */
class IdentifyViewModel : ViewModel() {

    /**
     * The [MapViewProxy] that this viewmodel will use to identify features in the MapView.
     *
     * Pass this object to the composable `MapView()` function that this view model is associated with.
     *
     * @since 200.4.0
     */
    val mapViewProxy = MapViewProxy()

    /**
     * Whether a loading indicator should be displayed.
     *
     * @since 200.4.0
     */
    var showProgressIndicator by mutableStateOf(false)

    /**
     * The attribute map of the last identified geoelement.
     *
     * @since 200.4.0
     */
    var identifiedAttributes: Map<String, Any?> by mutableStateOf(emptyMap())

    /**
     * The feature layer that contains recent mountain data, hosted on the ArcGIS Living Atlas of the World.
     *
     * @since 200.4.0
     */
    val portalItem = PortalItem(
        Portal.arcGISOnline(Portal.Connection.Anonymous),
        "9f3a674e998f461580006e626611f9ad"
    )
    /**
     * A map containing the [featureLayer] with recent mountain data.
     *
     * @since 200.4.0
     */
    val arcGISMap = ArcGISMap(portalItem)

    private var featureLayer: FeatureLayer? = null

    init {
        viewModelScope.launch {
            arcGISMap.load().onSuccess {
                arcGISMap.initialViewpoint = Viewpoint(40.559691, -111.869001, 150000.0)
                featureLayer = arcGISMap.operationalLayers.filterIsInstance<FeatureLayer>().firstOrNull()
            }
        }
    }
    private var currentIdentifyJob: Job? = null

    /**
     * Identifies the tapped screen coordinate in the provided [singleTapConfirmedEvent]. The attributes
     * of the identified geoelement are set to [identifiedAttributes] and the geoelement is selected.
     *
     * @since 200.4.0
     */
    fun identify(singleTapConfirmedEvent: SingleTapConfirmedEvent) {
        val layer = featureLayer ?: return
        currentIdentifyJob?.cancel()
        currentIdentifyJob = viewModelScope.launch {
            showProgressIndicator = true
            identifiedAttributes = emptyMap()
            layer.clearSelection()
            val result =
                mapViewProxy.identify(layer, singleTapConfirmedEvent.screenCoordinate, 20.dp)
            result.onSuccess { identifyLayerResult ->
                (identifyLayerResult.geoElements.firstOrNull() as? Feature)?.let {
                    identifiedAttributes = it.attributes
                    layer.selectFeature(it)
                }
            }
            showProgressIndicator = false
        }
    }
}
