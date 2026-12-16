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

package com.arcgismaps.toolkit.orientedimageryviewer

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.arcgismaps.exceptions.ArcGISException
import com.arcgismaps.geometry.Point
import com.arcgismaps.mapping.layers.OrientedImageryLayer
import com.arcgismaps.mapping.layers.orientedimagery.OrientedImage
import com.arcgismaps.mapping.layers.orientedimagery.OrientedImageType
import com.arcgismaps.mapping.view.DoubleXY
import com.arcgismaps.mapping.view.GraphicsOverlay
import com.arcgismaps.raster.OrientedImageRaster
import com.arcgismaps.raster.Raster
import com.arcgismaps.toolkit.geoviewcompose.MapViewProxy
import com.arcgismaps.toolkit.orientedimageryviewer.internal.ui.MarkerToolsButton
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

/**
 * Accessibility diagnostics for [OrientedImageryViewer], mirroring PopupTests.
 *
 * The Accessibility Test Framework checks rendered states for issues such as missing labels,
 * contrast and touch-target size. Like PopupTests, broad diagnostic tests log violations under
 * `A11Y` without failing, while focused marker-tool regressions fail on violations.
 * Passing is not proof of WCAG 2.2 A/AA
 * conformance: TalkBack reading/focus order, keyboard operation, gesture alternatives, text
 * scaling and meaningful image descriptions still require separate assessment.
 *
 * @since 300.2.0
 */
class OrientedImageryViewerTests {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var imageFile: File
    private lateinit var layer: OrientedImageryLayer
    private lateinit var viewerState: OrientedImageryViewerState
    private val location = Point(0.0, 0.0)
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    fun createLocalImages() {
        imageFile = File.createTempFile("viewer-a11y", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(100, 80, Bitmap.Config.ARGB_8888)
        try {
            imageFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            bitmap.recycle()
        }
        val images = List(2) { index ->
            mockk<OrientedImage>().also { image ->
                every { image.dataUri } returns imageFile.absolutePath
                every { image.type } returns OrientedImageType.Horizontal
                every { image.geometry } returns location
                every { image.attributes } returns mutableMapOf("Description" to "Test image ${index + 1}")
                coEvery { image.load() } returns Result.success(Unit)
                coEvery { image.createImageSpaceRaster() } answers { Result.success(createLocalRaster()) }
                coEvery { image.locationToImage(any()) } returns Result.success(DoubleXY(50.0, 40.0))
            }
        }
        val noAdjacentImage = mockk<ArcGISException>()
        every { noAdjacentImage.errorCode } returns 20
        every { noAdjacentImage.message } returns "No adjacent image query result is available"
        layer = mockk()
        every { layer.name } returns "Accessibility test viewer"
        every { layer.supportsSequentialNavigation } returns true
        every { layer.visibleFootprints } returns mutableListOf()
        coEvery { layer.searchImages(any(), any()) } returns Result.success(images)
        coEvery { layer.fetchAdjacentImage(any(), any()) } returns Result.failure(noAdjacentImage)
    }

    private fun createLocalRaster(): OrientedImageRaster {
        val fileRaster = Raster.createWithPath(imageFile.absolutePath)
        val raster = mockk<OrientedImageRaster>()
        // As in ImagePopupTests, delegate the native raster to a PNG without SDK-internal types.
        val coreRasterGetter = Raster::class.java.methods.single {
            it.name.startsWith("getCoreRaster") && it.parameterCount == 0
        }
        every { coreRasterGetter.invoke(raster) } returns coreRasterGetter.invoke(fileRaster)
        every { raster.rasterInfo } answers { fileRaster.rasterInfo }
        return raster
    }

    @After
    fun deleteLocalImage() {
        if (::imageFile.isInitialized) imageFile.delete()
    }

    private fun showViewer(activateImage: Boolean = false, failPopupCreation: Boolean = false) {
        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            viewerState = remember {
                OrientedImageryViewerState(MapViewProxy(), layer, GraphicsOverlay(), scope)
            }
            LaunchedEffect(viewerState) {
                // Avoid native footprint construction for the mocked images.
                viewerState.toggleActiveFootprint()
                viewerState.toggleAdditionalCameraLocations()
                if (activateImage) viewerState.searchImages(location).getOrThrow()
            }
            MaterialTheme {
                if (failPopupCreation) {
                    ViewerLayout(
                        viewerState = viewerState,
                        modifier = Modifier.fillMaxSize(),
                        title = viewerState.title,
                        onCreateImagePopup = { Result.failure(IllegalStateException("Test failure")) }
                    )
                } else {
                    OrientedImageryViewer(viewerState, Modifier.fillMaxSize())
                }
            }
        }
        if (activateImage) {
            composeTestRule.waitUntil(timeoutMillis = 10_000) {
                composeTestRule.onAllNodesWithContentDescription(context.getString(R.string.toolbar_popup))
                    .fetchSemanticsNodes().size == 1
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.checkAccessibility(false)
    }

    private fun text(resourceId: Int) = composeTestRule.onNodeWithText(context.getString(resourceId))

    private fun description(resourceId: Int) =
        composeTestRule.onNodeWithContentDescription(context.getString(resourceId))

    private fun SemanticsNodeInteraction.clickAndCheck() {
        assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.checkAccessibility(false)
    }

    private fun openSheet(resourceId: Int) {
        text(resourceId).performScrollTo()
        composeTestRule.checkAccessibility(false)
        text(resourceId).clickAndCheck()
    }

    private fun closeSheet() {
        // Both the viewer and sheet have a Close action; target only the dialog's action.
        composeTestRule.onNode(
            androidx.compose.ui.test.hasContentDescription(context.getString(R.string.toolbar_close)) and
                    hasAnyAncestor(isDialog())
        ).clickAndCheck()
        composeTestRule.onNodeWithText(viewerState.title).assertIsDisplayed()
    }

    /**
     * Given an empty viewer, when mode and overlay sheets are opened and changed,
     * then every rendered state is checked and unavailable controls expose disabled semantics.
     */
    @Test
    fun testEmptyViewerA11y() {
        showViewer()
        description(R.string.toolbar_popup).assertDoesNotExist()
        text(R.string.toolbar_explore).assertIsNotEnabled()
        openSheet(R.string.toolbar_mode)
        text(R.string.mode_selection_title).assertIsDisplayed()
        text(R.string.mode_selection_find_images).assertIsSelected().clickAndCheck()
        text(R.string.mode_selection_find_images).assertIsNotSelected().clickAndCheck()
        text(R.string.mode_selection_find_images).assertIsSelected()
        text(R.string.mode_selection_display_image).clickAndCheck()
        text(R.string.mode_selection_display_image).assertIsSelected()
        closeSheet()

        openSheet(R.string.toolbar_overlays)
        listOf(
            R.string.overlay_selection_current_footprint,
            R.string.overlay_selection_additional_footprints,
            R.string.overlay_selection_camera_locations
        ).forEach { text(it).assertIsToggleable().assertIsNotEnabled() }
        closeSheet()
    }

    /**
     * Given a viewer, when marker placement and each named symbol are selected,
     * then the marker tools, selection sheet and restored viewer are checked for accessibility.
     */
    @Test
    fun testMarkerToolsA11y() {
        showViewer()
        openSheet(R.string.toolbar_markers)
        text(R.string.marker_tools_select_marker).assertIsNotEnabled().performTouchInput { click() }
        composeTestRule.waitForIdle()
        text(R.string.marker_selection_title).assertDoesNotExist()
        text(R.string.marker_tools_mark_location).assertIsOff().clickAndCheck()
        text(R.string.marker_tools_mark_location).assertIsOn()
        text(R.string.marker_tools_select_marker).assertIsEnabled()
        listOf(
            R.string.marker_symbol_violet_square,
            R.string.marker_symbol_yellow_triangle,
            R.string.marker_symbol_orange_diamond
        ).forEach { symbol ->
            text(R.string.marker_tools_select_marker).performScrollTo().clickAndCheck()
            text(R.string.marker_selection_title).assertIsDisplayed()
            description(symbol).clickAndCheck()
            // Selection returns to marker tools; reopen to check selected radio semantics.
            text(R.string.marker_tools_select_marker).clickAndCheck()
            description(symbol).assertIsSelected()
            description(R.string.marker_selection_back).clickAndCheck()
        }
        text(R.string.marker_tools_clear_all_markers).performScrollTo().clickAndCheck()
        closeSheet()
    }

    /**
     * Given a viewer, when marker tools are opened in light theme,
     * then the marker labels remain readable and the sheet is checked for accessibility.
     */
    @Test
    fun testMarkerToolsContrastLightTheme() {
        checkMarkerToolsContrast(lightColorScheme())
    }

    /**
     * Given a viewer, when marker tools are opened in dark theme,
     * then the marker labels remain readable and the sheet is checked for accessibility.
     */
    @Test
    fun testMarkerToolsContrastDarkTheme() {
        checkMarkerToolsContrast(darkColorScheme())
    }

    private fun checkMarkerToolsContrast(colorScheme: ColorScheme) {
        var selectionCalls = 0
        composeTestRule.setContent {
            var isMarkingLocation by remember { mutableStateOf(false) }
            MaterialTheme(colorScheme = colorScheme) {
                Surface {
                    MarkerToolsButton(
                        isMarkingLocation = isMarkingLocation,
                        onAddMarker = { isMarkingLocation = !isMarkingLocation },
                        onSelectMarker = { selectionCalls++ },
                        onClearAllMarkers = {}
                    )
                }
            }
        }
        text(R.string.toolbar_markers).performClick()
        composeTestRule.waitForIdle()
        text(R.string.marker_tools_select_marker).performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.checkAccessibility(failOnViolation = true)

        // Use a real tap rather than invoking the disabled node's semantics action.
        text(R.string.marker_tools_select_marker).performTouchInput { click() }
        composeTestRule.runOnIdle { assertEquals(0, selectionCalls) }

        text(R.string.marker_tools_mark_location).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        text(R.string.marker_tools_select_marker).performScrollTo().assertIsEnabled().performClick()
        composeTestRule.runOnIdle { assertEquals(1, selectionCalls) }
        composeTestRule.checkAccessibility(failOnViolation = true)

        text(R.string.marker_tools_mark_location).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        text(R.string.marker_tools_select_marker).performScrollTo().assertIsNotEnabled()
            .performTouchInput { click() }
        composeTestRule.runOnIdle { assertEquals(1, selectionCalls) }
        composeTestRule.checkAccessibility(failOnViolation = true)
    }

    /**
     * Given two local images, when navigation, image details, overlays and exploration are used,
     * then each rendered state is checked, including navigation boundaries and toggle states.
     */
    @Test
    fun testActiveImageA11y() {
        showViewer(activateImage = true)
        description(R.string.toolbar_first_image).assertIsNotEnabled()
        description(R.string.toolbar_previous_image).assertIsNotEnabled()
        description(R.string.toolbar_next_image).assertIsEnabled().clickAndCheck()
        description(R.string.toolbar_next_image).assertIsNotEnabled()
        description(R.string.toolbar_last_image).assertIsNotEnabled()
        description(R.string.toolbar_previous_image).assertIsEnabled().clickAndCheck()
        description(R.string.toolbar_last_image).clickAndCheck()
        description(R.string.toolbar_first_image).clickAndCheck()

        description(R.string.toolbar_popup).clickAndCheck()
        text(R.string.image_details_title).assertIsDisplayed()
        composeTestRule.onNodeWithText(viewerState.title).assertDoesNotExist()
        description(R.string.image_details_close).clickAndCheck()
        composeTestRule.onNodeWithText(viewerState.title).assertIsDisplayed()

        openSheet(R.string.toolbar_overlays)
        text(R.string.overlay_selection_current_footprint).assertIsEnabled().assertIsOff()
        text(R.string.overlay_selection_additional_footprints).assertIsEnabled().assertIsOff()
        text(R.string.overlay_selection_camera_locations).performScrollTo().assertIsOff().clickAndCheck()
        text(R.string.overlay_selection_camera_locations).assertIsOn().clickAndCheck()
        text(R.string.overlay_selection_camera_locations).assertIsOff()
        closeSheet()

        openSheet(R.string.toolbar_explore)
        text(R.string.explore_sequential).assertIsOff().clickAndCheck()
        text(R.string.explore_sequential).assertIsOn().clickAndCheck()
        text(R.string.explore_sequential).assertIsOff()
        closeSheet()
    }

    /**
     * Given an image whose popup creation fails, when its popup action is invoked,
     * then the error snackbar is checked and the viewer remains available.
     */
    @Test
    fun testPopupErrorA11y() {
        showViewer(activateImage = true, failPopupCreation = true)
        description(R.string.toolbar_popup).clickAndCheck()
        text(R.string.popup_creation_failed).assertIsDisplayed()
        composeTestRule.onNodeWithText(viewerState.title).assertIsDisplayed()
        text(R.string.image_details_title).assertDoesNotExist()
    }
}
