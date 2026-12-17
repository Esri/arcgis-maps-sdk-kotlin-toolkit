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

package com.arcgismaps.toolkit.featureforms

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.arcgismaps.toolkit.featureforms.internal.components.base.BaseTextField
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

class BaseTextFieldTests {

    @get:Rule
    val composeTestRule = createComposeRule()

    /**
     * The content description of the text field node in the semantic tree.
     */
    val textFieldContentDescription = "outlined text field"

    /**
     * Given a BaseTextField
     * When an initial value is set
     * Then the onValueChange callback is not invoked
     *
     * @since 300.3.0
     */
    @Test
    fun initialTextIsDisplayedWithoutInvokingOnValueChange() {
        val changedValues = mutableListOf<String>()
        composeTestRule.setContent {
            BaseTextField(
                text = "Initial value",
                onValueChange = changedValues::add,
                isEditable = true,
                label = "Text Field",
                placeholder = "Placeholder",
                supportingText = "",
                isError = false,
                isRequired = false,
                singleLine = false,
                hasValueExpression = false
            )
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(textFieldContentDescription)
            .assertIsDisplayed()
            .assertEditableTextEquals("Initial value")
        assertThat(changedValues).isEmpty()
    }

    /**
     * Given a BaseTextField
     * When user input changes text
     * Then the onValueChange is invoked
     *
     * @since 300.3.0
     */
    @Test
    fun userInputUpdatesTextAndInvokesOnValueChange() {
        var text by mutableStateOf("")
        val changedValues = mutableListOf<String>()
        composeTestRule.setContent {
            BaseTextField(
                text = text,
                onValueChange = { newText ->
                    changedValues += newText
                    text = newText
                },
                isEditable = true,
                label = "Text Field",
                placeholder = "Placeholder",
                supportingText = "",
                isError = false,
                isRequired = false,
                singleLine = false,
                hasValueExpression = false
            )
        }

        val textField = composeTestRule.onNodeWithContentDescription(textFieldContentDescription)
        textField.performTextInput("Hello World")
        composeTestRule.waitForIdle()

        textField.assertEditableTextEquals("Hello World")
        assertThat(text).isEqualTo("Hello World")
        assertThat(changedValues).containsExactly("Hello World")
    }

    /**
     * Given an editable BaseTextField
     * When it is recomposed with a new value of `text`
     * Then the BaseTextField is updated
     * And onValueChange is not raised
     *
     * @since 300.3.0
     */
    @Test
    fun updatedInputTextSyncsWithEditableTextField() {
        var text by mutableStateOf("Initial value")
        val changedValues = mutableListOf<String>()
        composeTestRule.setContent {
            BaseTextField(
                text = text,
                onValueChange = changedValues::add,
                isEditable = true,
                label = "Text Field",
                placeholder = "Placeholder",
                supportingText = "",
                isError = false,
                isRequired = false,
                singleLine = false,
                hasValueExpression = false
            )
        }

        val textField = composeTestRule.onNodeWithContentDescription(textFieldContentDescription)
        textField.assertEditableTextEquals("Initial value")

        composeTestRule.runOnIdle {
            text = "Updated externally"
        }
        composeTestRule.waitForIdle()

        textField.assertEditableTextEquals("Updated externally")
        assertThat(changedValues).isEmpty()
    }

    /**
     * Given a non-editable BaseTextField
     * When it is recomposed with a new value of `text`
     * Then the BaseTextField is updated
     * And onValueChange is not raised
     *
     * @since 300.3.0
     */
    @Test
    fun updatedInputTextSyncsWithReadOnlyTextField() {
        var text by mutableStateOf("Initial value")
        val changedValues = mutableListOf<String>()
        composeTestRule.setContent {
            BaseTextField(
                text = text,
                onValueChange = changedValues::add,
                isEditable = false,
                label = "Text Field",
                placeholder = "Placeholder",
                supportingText = "",
                isError = false,
                isRequired = false,
                singleLine = false,
                hasValueExpression = false
            )
        }

        composeTestRule.onNodeWithText("Initial value").assertIsDisplayed()
        composeTestRule.runOnIdle {
            text = "Updated externally"
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Updated externally").assertIsDisplayed()

        assertThat(changedValues).isEmpty()
    }

    /**
     * Given a BaseTextField
     * When the field is cleared via the clear trailing icon
     * Then the text field is cleared
     * And the onValueChange is invoked with an empty string
     *
     * @since 300.3.0
     */
    @Test
    fun clearButtonEmitsOneEmptyValueAndClearsTextFieldState() {
        var text by mutableStateOf("Value to clear")
        val changedValues = mutableListOf<String>()
        composeTestRule.setContent {
            BaseTextField(
                text = text,
                onValueChange = { newText ->
                    changedValues += newText
                    text = newText
                },
                isEditable = true,
                label = "Text Field",
                placeholder = "Placeholder",
                supportingText = "",
                isError = false,
                isRequired = false,
                singleLine = true,
                hasValueExpression = false
            )
        }

        composeTestRule.onNodeWithContentDescription("Clear text button")
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(textFieldContentDescription)
            .assertEditableTextEquals("")
        assertThat(text).isEmpty()
        assertThat(changedValues).containsExactly("")
    }

    /**
     * Given a BaseTextField
     * When inputs are given in sequence
     * Then onValueChanged in invoked in the correct order with the correct text
     *
     * @since 300.3.0
     */
    @Test
    fun sequentialInputsInvokeOnValueChangeWithCurrentText() {
        var text by mutableStateOf("")
        val changedValues = mutableListOf<String>()
        composeTestRule.setContent {
            BaseTextField(
                text = text,
                onValueChange = { newText ->
                    changedValues += newText
                    text = newText
                },
                isEditable = true,
                label = "Text Field",
                placeholder = "Placeholder",
                supportingText = "",
                isError = false,
                isRequired = false,
                singleLine = false,
                hasValueExpression = false
            )
        }

        val textField = composeTestRule.onNodeWithContentDescription(textFieldContentDescription)
        textField.performTextInput("A")
        composeTestRule.waitForIdle()
        textField.performTextInput("B")
        composeTestRule.waitForIdle()

        textField.assertEditableTextEquals("AB")
        assertThat(changedValues).containsExactly("A", "AB").inOrder()
    }
}
