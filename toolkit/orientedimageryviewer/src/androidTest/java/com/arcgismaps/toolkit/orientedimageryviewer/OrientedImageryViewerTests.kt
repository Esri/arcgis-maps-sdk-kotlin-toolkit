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
import android.view.View
import androidx.annotation.StringRes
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.LayoutDirection
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.matcher.RootMatchers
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.hamcrest.Matchers.instanceOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File

/**
 * Accessibility diagnostics for [OrientedImageryViewer].
 *
 * The Accessibility Test Framework checks rendered states for issues such as missing labels,
 * contrast and touch-target size. Broad diagnostic tests log violations under
 * `A11Y` without failing, while focused marker-tool regressions fail on violations.
 *
 * Passing is not proof of WCAG 2.2 A/AA conformance:
 * TalkBack reading/focus order, keyboard traversal, gesture alternatives, rendered
 * text clipping/contrast and meaningful image descriptions still require separate assessment.
 * Configuration overrides exercise reachability, not visual or manual conformance.
 * Personal-information input, autofill and input-error criteria are not applicable to these
 * viewer controls because they do not contain editable fields.
 *
 * @since 300.3.0
 */
class OrientedImageryViewerTests {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var imageFile: File
    private lateinit var layer: OrientedImageryLayer
    private lateinit var viewerState: OrientedImageryViewerState
    private lateinit var viewerScope: CoroutineScope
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

    private fun showViewer(
        activateImage: Boolean = false,
        failPopupCreation: Boolean = false,
        configuration: DeviceConfigurationOverride = DeviceConfigurationOverride.FontScale(1f)
    ) {
        composeTestRule.setContent {
            val scope = rememberCoroutineScope()
            viewerScope = scope
            var isViewerVisible by remember { mutableStateOf(true) }
            viewerState = remember {
                OrientedImageryViewerState(MapViewProxy(), layer, GraphicsOverlay(), scope)
            }
            LaunchedEffect(viewerState) {
                // Avoid native footprint construction for the mocked images.
                viewerState.toggleActiveFootprint()
                viewerState.toggleAdditionalCameraLocations()
                if (activateImage) viewerState.searchImages(location).getOrThrow()
            }
            DeviceConfigurationOverride(configuration) {
                MaterialTheme {
                    Surface(modifier = Modifier.fillMaxSize().testTag("ViewerTestHost")) {
                        if (isViewerVisible) {
                            if (failPopupCreation) {
                                ViewerLayout(
                                    viewerState = viewerState,
                                    modifier = Modifier.fillMaxSize(),
                                    title = viewerState.title,
                                    onCreateImagePopup = {
                                        Result.failure(IllegalStateException("Test failure"))
                                    },
                                    onDismiss = { isViewerVisible = false }
                                )
                            } else {
                                OrientedImageryViewer(
                                    viewerState,
                                    Modifier.fillMaxSize(),
                                    onDismiss = { isViewerVisible = false }
                                )
                            }
                        }
                    }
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
        composeTestRule.checkAccessibility(failOnViolation = false)
    }

    private fun text(@StringRes resourceId: Int) =
        composeTestRule.onNodeWithText(context.getString(resourceId))

    private fun description(@StringRes resourceId: Int) =
        composeTestRule.onNodeWithContentDescription(context.getString(resourceId))

    private fun SemanticsNodeInteraction.assertRole(role: Role) =
        assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, role))

    private fun SemanticsNodeInteraction.clickAndCheck() {
        assertIsDisplayed().assertIsEnabled().assertHasClickAction()
            .performSemanticsAction(SemanticsActions.OnClick) { action -> assertTrue(action()) }
        composeTestRule.waitForIdle()
        composeTestRule.checkAccessibility(failOnViolation = false)
    }

    private fun openSheet(@StringRes resourceId: Int, dialogSize: DpSize? = null) {
        text(resourceId).performScrollTo().assertRole(Role.Checkbox)
        composeTestRule.checkAccessibility(failOnViolation = false)
        text(resourceId).clickAndCheck()
        composeTestRule.onNode(isDialog()).assertIsDisplayed()
        if (dialogSize != null) {
            constrainDialogRoot(dialogSize)
            assertDialogSize(dialogSize)
            composeTestRule.checkAccessibility(failOnViolation = false)
        }
    }

    private fun constrainDialogRoot(size: DpSize) {
        val width = with(composeTestRule.density) { size.width.roundToPx() }
        val height = with(composeTestRule.density) { size.height.roundToPx() }
        onView(instanceOf(DialogWindowProvider::class.java))
            .inRoot(RootMatchers.isDialog())
            .perform(object : ViewAction {
                override fun getConstraints() = instanceOf<View>(DialogWindowProvider::class.java)

                override fun getDescription() = "Constrain the sheet's native Compose root to $size"

                override fun perform(uiController: UiController, view: View) {
                    // Window size is reset on recomposition; constrain its content root instead.
                    view.layoutParams = view.layoutParams.apply {
                        this.width = width
                        this.height = height
                    }
                }
            })
        composeTestRule.waitForIdle()
    }

    private fun assertDialogSize(size: DpSize) {
        composeTestRule.onNode(isDialog())
            .assertWidthIsEqualTo(size.width)
            .assertHeightIsEqualTo(size.height)
    }

    private fun closeSheet() {
        // Both the viewer and sheet have a Close action; target only the dialog's action.
        val close = composeTestRule.onNode(
            hasContentDescription(context.getString(R.string.toolbar_close)) and
                    hasAnyAncestor(isDialog())
        ).assertRole(Role.Button)
        if (hasAnyAncestor(hasScrollAction()).matches(close.fetchSemanticsNode())) {
            close.performScrollTo()
        }
        close.clickAndCheck()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        composeTestRule.onNodeWithText(viewerState.title).assertIsDisplayed()
    }

    /**
     * Given an empty viewer, when mode and overlay sheets are opened and changed,
     * then every rendered state is checked and unavailable controls expose disabled semantics.
     */
    @Test
    fun testEmptyViewerA11y() {
        showViewer()
        text(R.string.message_no_image).assertIsDisplayed()
        description(R.string.toolbar_popup).assertDoesNotExist()
        text(R.string.toolbar_explore).assertIsNotEnabled()
        openSheet(R.string.toolbar_mode)
        text(R.string.mode_selection_title).assertIsDisplayed()
        text(R.string.mode_selection_find_images).assertRole(Role.Checkbox).assertIsSelected().clickAndCheck()
        text(R.string.mode_selection_find_images).assertIsNotSelected().clickAndCheck()
        text(R.string.mode_selection_find_images).assertIsSelected()
        text(R.string.mode_selection_display_image).clickAndCheck()
        text(R.string.mode_selection_display_image).assertRole(Role.Checkbox).assertIsSelected()
        closeSheet()

        openSheet(R.string.toolbar_overlays)
        listOf(
            R.string.overlay_selection_current_footprint,
            R.string.overlay_selection_additional_footprints,
            R.string.overlay_selection_camera_locations
        ).forEach {
            text(it).performScrollTo().assertRole(Role.Switch).assertIsToggleable().assertIsNotEnabled()
            composeTestRule.checkAccessibility(failOnViolation = false)
        }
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
        text(R.string.marker_tools_mark_location).assertRole(Role.Switch).assertIsOff().clickAndCheck()
        text(R.string.marker_tools_mark_location).assertIsOn()
        text(R.string.marker_tools_select_marker).assertIsEnabled()
        val symbols = listOf(
            R.string.marker_symbol_violet_square,
            R.string.marker_symbol_yellow_triangle,
            R.string.marker_symbol_orange_diamond
        )
        symbols.forEach { symbol ->
            text(R.string.marker_tools_select_marker).performScrollTo().clickAndCheck()
            text(R.string.marker_selection_title).assertIsDisplayed()
            symbols.forEach {
                description(it).assertRole(Role.RadioButton).assertHasClickAction()
                    .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            }
            description(symbol).clickAndCheck()
            // Selection returns to marker tools; reopen to check selected radio semantics.
            text(R.string.marker_tools_select_marker).clickAndCheck()
            description(symbol).assertIsSelected()
            symbols.filter { it != symbol }.forEach { description(it).assertIsNotSelected() }
            description(R.string.marker_selection_back).clickAndCheck()
        }
        text(R.string.marker_tools_clear_all_markers).performScrollTo().clickAndCheck()
        text(R.string.marker_tools_mark_location).assertIsOn().clickAndCheck()
        text(R.string.marker_tools_mark_location).assertIsOff()
        text(R.string.marker_tools_select_marker).assertIsNotEnabled()
        closeSheet()
    }

    /**
     * Given standalone marker tools in light theme, when marker placement is toggled,
     * then accessibility checks fail on violations and marker selection invokes its callback only when enabled.
     */
    @Test
    fun testMarkerToolsContrastLightTheme() {
        checkMarkerToolsContrast(lightColorScheme())
    }

    /**
     * Given standalone marker tools in dark theme, when marker placement is toggled,
     * then accessibility checks fail on violations and marker selection invokes its callback only when enabled.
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
        composeTestRule.checkAccessibility(failOnViolation = true)
        text(R.string.toolbar_markers).performClick()
        composeTestRule.waitForIdle()
        text(R.string.marker_tools_select_marker).performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        composeTestRule.checkAccessibility(failOnViolation = true)

        // Disabled controls must not invoke callbacks through pointer input.
        text(R.string.marker_tools_select_marker).performTouchInput { click() }
        composeTestRule.runOnIdle { assertEquals(0, selectionCalls) }

        text(R.string.marker_tools_mark_location).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        text(R.string.marker_tools_mark_location).assertRole(Role.Switch).assertIsOn()
        text(R.string.marker_tools_select_marker).performScrollTo().assertIsEnabled()
        composeTestRule.checkAccessibility(failOnViolation = true)
        text(R.string.marker_tools_select_marker).performClick()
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
        listOf(
            R.string.toolbar_first_image,
            R.string.toolbar_previous_image,
            R.string.toolbar_next_image,
            R.string.toolbar_last_image,
            R.string.toolbar_popup
        ).forEach {
            description(it).assertRole(Role.Button).assertHasClickAction()
                .assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp)
        }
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
        text(R.string.explore_sequential).assertRole(Role.Switch).assertIsOff().clickAndCheck()
        text(R.string.explore_sequential).assertIsOn()
        closeSheet()
        description(R.string.toolbar_first_image).assertDoesNotExist()
        description(R.string.toolbar_last_image).assertDoesNotExist()
        description(R.string.toolbar_previous_image).assertIsNotEnabled()
        description(R.string.toolbar_next_image).assertIsNotEnabled()
        openSheet(R.string.toolbar_explore)
        text(R.string.explore_sequential).clickAndCheck()
        text(R.string.explore_sequential).assertIsOff()
        closeSheet()
    }

    /**
     * Given an image whose popup creation fails, when its popup action is invoked,
     * then the error snackbar exposes a polite live region and the viewer remains available.
     */
    @Test
    fun testPopupErrorA11y() {
        showViewer(activateImage = true, failPopupCreation = true)
        description(R.string.toolbar_popup).clickAndCheck()
        text(R.string.popup_creation_failed).assertIsDisplayed().assert(
            hasAnyAncestor(
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            )
        )
        composeTestRule.onNodeWithText(viewerState.title).assertIsDisplayed()
        text(R.string.image_details_title).assertDoesNotExist()
    }

    /**
     * Given a viewer, when the close action is invoked,
     * then the viewer is dismissed and the close action is no longer available.
     */
    @Test
    fun testViewerDismissA11y() {
        showViewer()
        description(R.string.toolbar_close).assertRole(Role.Button)
            .assertTouchWidthIsEqualTo(48.dp).assertTouchHeightIsEqualTo(48.dp).clickAndCheck()
        composeTestRule.onNodeWithText(viewerState.title).assertDoesNotExist()
        description(R.string.toolbar_close).assertDoesNotExist()
    }

    /**
     * Given a viewer, when the image search returns no results,
     * then the no-results message is displayed and the explore action is disabled.
     */
    @Test
    fun testNoSearchResultsA11y() {
        coEvery { layer.searchImages(any(), any()) } returns Result.success(emptyList())
        showViewer()
        composeTestRule.runOnIdle {
            viewerScope.launch {
                assertEquals(ImageSearchStatus.NoImagesFound, viewerState.searchImages(location).getOrThrow())
            }
        }
        composeTestRule.waitForIdle()
        text(R.string.no_images_found_for_tapped_location).assertIsDisplayed()
        description(R.string.toolbar_popup).assertDoesNotExist()
        text(R.string.toolbar_explore).assertIsNotEnabled()
        composeTestRule.checkAccessibility(failOnViolation = false)
    }

    /**
     * Given a pending image search, when it completes with no results,
     * then progress is replaced by the no-results message; while pending, the popup action is absent
     * and exploration is disabled. Both rendered states are checked for accessibility.
     */
    @Test
    fun testSearchLoadingA11y() {
        val searchReady = CompletableDeferred<Unit>()
        coEvery { layer.searchImages(any(), any()) } coAnswers {
            searchReady.await()
            Result.success(emptyList())
        }
        showViewer()
        try {
            composeTestRule.runOnIdle {
                viewerScope.launch { viewerState.searchImages(location).getOrThrow() }
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("OrientedImageryProgressIndicator").assertIsDisplayed()
            description(R.string.toolbar_popup).assertDoesNotExist()
            text(R.string.toolbar_explore).assertIsNotEnabled()
            composeTestRule.checkAccessibility(failOnViolation = false)
        } finally {
            searchReady.complete(Unit)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("OrientedImageryProgressIndicator").assertDoesNotExist()
        text(R.string.no_images_found_for_tapped_location).assertIsDisplayed()
        composeTestRule.checkAccessibility(failOnViolation = false)
    }

    /**
     * Given a failed image search, when another search is requested through the viewer state,
     * then the error message is replaced by the no-results message and both states are checked.
     */
    @Test
    fun testSearchErrorAndRetryA11y() {
        coEvery { layer.searchImages(any(), any()) } returnsMany listOf(
            Result.failure(IllegalStateException("Test search failure")),
            Result.success(emptyList())
        )
        showViewer()
        composeTestRule.runOnIdle {
            viewerScope.launch { assertTrue(viewerState.searchImages(location).isFailure) }
        }
        composeTestRule.waitForIdle()
        text(R.string.image_search_failed).assertIsDisplayed()
        composeTestRule.checkAccessibility(failOnViolation = false)

        composeTestRule.runOnIdle {
            viewerScope.launch {
                assertEquals(ImageSearchStatus.NoImagesFound, viewerState.searchImages(location).getOrThrow())
            }
        }
        composeTestRule.waitForIdle()
        text(R.string.image_search_failed).assertDoesNotExist()
        text(R.string.no_images_found_for_tapped_location).assertIsDisplayed()
        composeTestRule.checkAccessibility(failOnViolation = false)
    }

    /**
     * Given a viewer at 200% font scale with RTL layout, when its mode, overlay and marker sheets are used,
     * then sheet controls remain reachable, marker selection works, and Back dismisses the sheet.
     * The exercised states are checked for accessibility.
     */
    @Test
    fun testEnlargedTextRtlViewerA11y() {
        showViewer(
            configuration = DeviceConfigurationOverride.FontScale(2f) then
                    DeviceConfigurationOverride.LayoutDirection(LayoutDirection.Rtl)
        )
        checkSheetsRemainReachable()
    }

    /**
     * Given a 320 by 240 dp viewer and native sheet roots, when its mode, overlay and marker sheets are used,
     * then their dimensions, control reachability, marker selection and sheet dismissal are checked.
     */
    @Test
    fun testCompactLandscapeViewerA11y() {
        val size = DpSize(320.dp, 240.dp)
        showViewer(
            // Fit inside the device without density downscaling, which also shrinks touch targets.
            configuration = DeviceConfigurationOverride.ForcedSize(size)
        )
        composeTestRule.onNodeWithTag("ViewerTestHost")
            .assertWidthIsEqualTo(size.width).assertHeightIsEqualTo(size.height)
        checkSheetsRemainReachable(dialogSize = size)
    }

    private fun checkSheetsRemainReachable(dialogSize: DpSize? = null) {
        openSheet(R.string.toolbar_mode, dialogSize)
        text(R.string.mode_selection_find_images).assertIsDisplayed().assertIsSelected()
        text(R.string.mode_selection_display_image).clickAndCheck()
        closeSheet()
        openSheet(R.string.toolbar_overlays, dialogSize)
        text(R.string.overlay_selection_camera_locations).performScrollTo().assertIsDisplayed()
        composeTestRule.checkAccessibility(failOnViolation = false)
        closeSheet()
        openSheet(R.string.toolbar_markers, dialogSize)
        text(R.string.marker_tools_mark_location).performScrollTo().clickAndCheck()
        text(R.string.marker_tools_select_marker).performScrollTo().clickAndCheck()
        if (dialogSize != null) assertDialogSize(dialogSize)
        description(R.string.marker_symbol_orange_diamond).performScrollTo().clickAndCheck()
        if (dialogSize != null) assertDialogSize(dialogSize)
        pressBack()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        composeTestRule.checkAccessibility(failOnViolation = false)
        description(R.string.toolbar_close).assertIsDisplayed()
    }
}
