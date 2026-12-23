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
import android.graphics.Canvas
import android.util.Log
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.onChildren
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResultDescriptor
import com.google.android.apps.common.testing.accessibility.framework.Parameters
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.google.android.apps.common.testing.accessibility.framework.utils.contrast.BitmapImage
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Checks every rendered root, including bottom-sheet dialogs, using the same preset as PopupTests.
 * Supplies window captures in screen coordinates rather than ATF's View.draw() reconstruction.
 * With [failOnViolation] disabled, inspect `A11Y` warnings in instrumentation logs.
 * These automated checks are not a complete WCAG 2.2 Level A/AA conformance assessment.
 */
@OptIn(InternalComposeUiApi::class)
internal fun ComposeContentTestRule.checkAccessibility(failOnViolation: Boolean = true) {
    val descriptor = AccessibilityCheckResultDescriptor()
    val validator = AccessibilityValidator()
        .setCheckPreset(AccessibilityCheckPreset.PRERELEASE)
        .setRunChecksFromRootView(true)
        .setCaptureScreenshots(false)
        .setThrowExceptionFor(if (failOnViolation) AccessibilityCheckResultType.WARNING else null)
        .addCheckListener { _, results ->
            val violations = results.filter {
                it.type == AccessibilityCheckResultType.ERROR ||
                        it.type == AccessibilityCheckResultType.WARNING
            }
            Log.w("A11Y", "${violations.size} accessibility violation(s)")
            violations.forEach { result ->
                Log.w("A11Y", "[${result.type}] ${descriptor.describeResult(result)}")
                result.element?.let { element ->
                    Log.w(
                        "A11Y",
                        "[${result.sourceCheckClass.simpleName}] " +
                                "class=${element.className}, resource=${element.resourceName}, " +
                                "testTag=${element.testTag}, bounds=${element.boundsInScreen}, " +
                                "text=${element.text}, description=${element.contentDescription}, " +
                                "state=${element.stateDescription}, visible=${element.isVisibleToUser}, " +
                                "clickable=${element.isClickable}, scrollable=${element.isScrollable}"
                    )
                }
            }
        }

    enableAccessibilityChecks(accessibilityValidator = validator)
    try {
        val roots = onAllNodes(isRoot())
        repeat(roots.fetchSemanticsNodes().size) { index ->
            val root = roots[index]
            val node = root.fetchSemanticsNode()
            val view = (checkNotNull(node.root) as ViewRootForTest).view.rootView
            val parameters = Parameters()
            if (node.size.width == 0 || node.size.height == 0) {
                runOnIdle { validator.check(view, parameters) }
            } else {
                // The synthetic root is above IsDialog, so capture its dialog child to select
                // the dialog's Window rather than the activity's Window.
                val dialogs = root.onChildren().filter(isDialog())
                val captureTarget = if (dialogs.fetchSemanticsNodes().isEmpty()) root else dialogs[0]
                val position = captureTarget.fetchSemanticsNode().positionOnScreen
                val capture = captureTarget.captureToImage().asAndroidBitmap()
                val left = position.x.roundToInt()
                val top = position.y.roundToInt()
                // ATF indexes captures with screen bounds, including a dialog's window offset.
                val screenCapture = Bitmap.createBitmap(
                    capture.width + max(0, left),
                    capture.height + max(0, top),
                    Bitmap.Config.ARGB_8888
                )
                try {
                    Canvas(screenCapture).drawBitmap(capture, left.toFloat(), top.toFloat(), null)
                    parameters.putScreenCapture(BitmapImage(screenCapture))
                    runOnIdle { validator.check(view, parameters) }
                } finally {
                    screenCapture.recycle()
                    capture.recycle()
                }
            }
        }
    } finally {
        disableAccessibilityChecks()
    }
}
