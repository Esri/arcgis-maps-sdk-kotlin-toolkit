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

import android.util.Log
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResultDescriptor
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator

/**
 * Checks every rendered root, including bottom-sheet dialogs, using the same preset as PopupTests.
 * With [failOnViolation] disabled, inspect `A11Y` warnings in instrumentation logs.
 * These automated checks are not a complete WCAG 2.2 Level A/AA conformance assessment.
 */
internal fun ComposeContentTestRule.checkAccessibility(failOnViolation: Boolean = true) {
    val descriptor = AccessibilityCheckResultDescriptor()
    val validator = AccessibilityValidator()
        .setCheckPreset(AccessibilityCheckPreset.PRERELEASE)
        .setRunChecksFromRootView(true)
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
            roots[index].tryPerformAccessibilityChecks()
        }
    } finally {
        disableAccessibilityChecks()
    }
}
