/*
 * Copyright 2023 Esri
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

package com.arcgismaps.toolkit.featureformsapp.screens.bottomsheet

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints.Companion.Infinity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import kotlin.math.roundToInt

private val SideSheetMinWidth = 400.dp
private val SideSheetMaxWidth = 600.dp

/**
 * A custom layout that places the [sheetContent] in the center of the screen if the [windowSizeClass]
 * is less than Expanded. The [sheetContent] is shown as a side sheet on the right side of the
 * screen if the [windowSizeClass] is Expanded or greater. The side sheet uses 40% of the available
 * width, bounded to between 400 and 600 dp where space permits.
 *
 * @param windowSizeClass The current [WindowSizeClass].
 * @param sheetOffsetY An offset in pixels for the [sheetContent] in the Y axis.
 * @param modifier The [Modifier]
 * @param maxWidth The width cap for the centered bottom sheet. By default, it can use all available
 * width.
 * @param sheetContent The sheet content lambda which is passed the width and height of the layout in pixels.
 */
@Composable
fun SheetLayout(
    windowSizeClass: WindowSizeClass,
    sheetOffsetY: () -> Float,
    modifier: Modifier = Modifier,
    maxWidth: Dp = Infinity.dp,
    anchoredContent: (@Composable () -> Unit)? = null,
    sheetContent: @Composable (Int, Int) -> Unit,
) {
    // Show as a side sheet if the current width is at least the EXPANDED breakpoint.
    val showAsSideSheet = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    SubcomposeLayout(modifier = modifier.clipToBounds()) { constraints ->
        val availableWidth = constraints.maxWidth
        val preferredWidth = if (showAsSideSheet) {
            (availableWidth * 0.4f).roundToInt()
                .coerceIn(SideSheetMinWidth.roundToPx(), SideSheetMaxWidth.roundToPx())
        } else {
            maxWidth.roundToPx()
        }
        val layoutWidth = preferredWidth.coerceAtMost(availableWidth)
        // use all the available height
        val layoutHeight = constraints.maxHeight
        var anchoredContentPlaceable: Placeable? = null
        anchoredContent?.let {
            anchoredContentPlaceable = subcompose(0) {
                anchoredContent()
            }[0].measure(
                constraints
                    .copy(
                        minWidth = layoutWidth,
                        maxWidth = layoutWidth,
                        minHeight = 0,
                        maxHeight = layoutHeight
                    )
            )
        }

        val anchoredContentHeight = anchoredContentPlaceable?.height ?: 0
        val bodyHeight = layoutHeight - anchoredContentHeight
        // measure the sheet content with the constraints
        val sheetPlaceable = subcompose(1) {
            sheetContent(layoutWidth, bodyHeight)
        }[0].measure(
            constraints.copy(
                minWidth = layoutWidth,
                maxWidth = layoutWidth,
                minHeight = constraints.minHeight.coerceAtMost(bodyHeight),
                maxHeight = bodyHeight
            )
        )
        val sheetOffsetX = if (showAsSideSheet) {
            // anchor on right edge of the screen
            Integer.max(0, (constraints.maxWidth - sheetPlaceable.width))
        } else {
            // anchor in the center of the screen
            Integer.max(0, (constraints.maxWidth - sheetPlaceable.width) / 2)
        }
        layout(constraints.maxWidth, layoutHeight) {
            sheetPlaceable.place(sheetOffsetX, sheetOffsetY().roundToInt())
            anchoredContentPlaceable?.place(sheetOffsetX, layoutHeight  - anchoredContentHeight)
        }
    }
}
