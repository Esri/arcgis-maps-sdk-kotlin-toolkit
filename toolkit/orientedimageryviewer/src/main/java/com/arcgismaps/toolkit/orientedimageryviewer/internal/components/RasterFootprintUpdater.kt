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

import com.arcgismaps.mapping.Viewpoint
import com.arcgismaps.mapping.view.DoubleXY
import kotlin.math.abs

/**
 * Filters SDK viewpoint events before refining a raster's footprint. Event bookkeeping deliberately
 * uses plain fields: receiving a viewpoint event must not invalidate the Compose image hierarchy.
 * Create a new updater for each active image revision.
 */
internal class RasterFootprintUpdater(
    private val canUpdate: () -> Boolean,
    private val pixelCorners: (Viewpoint) -> List<DoubleXY>?,
    private val updateFootprint: (List<DoubleXY>) -> Unit
) {
    private var latestViewpoint: Viewpoint? = null
    private var isFramed = false
    private var lastCorners: List<DoubleXY>? = null

    fun onViewpointChanged(viewpoint: Viewpoint) {
        latestViewpoint = viewpoint
        refresh()
    }

    fun onImageFramed(fullImageCorners: List<DoubleXY>?) {
        if (!isFramed) {
            // The default SDK footprint already covers the full image.
            lastCorners = fullImageCorners
            isFramed = true
        }
        refresh()
    }

    private fun refresh() {
        if (!isFramed || !canUpdate()) return
        val viewpoint = latestViewpoint ?: return
        val corners = pixelCorners(viewpoint) ?: return
        val previous = lastCorners
        // Compare against the last submitted corners, not the last event, so small genuine
        // movements accumulate rather than being suppressed indefinitely.
        if (previous != null && corners.size == previous.size && corners.indices.all { index ->
                abs(corners[index].x - previous[index].x) <= PIXEL_TOLERANCE &&
                        abs(corners[index].y - previous[index].y) <= PIXEL_TOLERANCE
            }
        ) return
        lastCorners = corners.toList()
        updateFootprint(corners)
    }

    private companion object {
        const val PIXEL_TOLERANCE = 0.01
    }
}
