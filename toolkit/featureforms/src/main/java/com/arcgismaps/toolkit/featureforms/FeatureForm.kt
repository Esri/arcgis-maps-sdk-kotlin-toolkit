/*
 *
 *  Copyright 2024 Esri
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */

package com.arcgismaps.toolkit.featureforms

import android.Manifest
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.navigation.FloatingWindow
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.DialogNavigator
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.arcgismaps.data.ArcGISFeature
import com.arcgismaps.mapping.featureforms.AttachmentsFormElement
import com.arcgismaps.mapping.featureforms.BarcodeScannerFormInput
import com.arcgismaps.mapping.featureforms.FeatureForm
import com.arcgismaps.mapping.featureforms.FieldFormElement
import com.arcgismaps.mapping.featureforms.FormElement
import com.arcgismaps.mapping.featureforms.FormInput
import com.arcgismaps.mapping.featureforms.GroupFormElement
import com.arcgismaps.mapping.featureforms.TextFormElement
import com.arcgismaps.mapping.featureforms.UtilityAssociationFeatureCandidate
import com.arcgismaps.mapping.featureforms.UtilityAssociationFeatureSource
import com.arcgismaps.mapping.featureforms.UtilityAssociationsFormElement
import com.arcgismaps.toolkit.featureforms.internal.components.dialogs.SavingEditsDialog
import com.arcgismaps.toolkit.featureforms.internal.editor.FeatureFormTopBar
import com.arcgismaps.toolkit.featureforms.internal.editor.ManagerOverview
import com.arcgismaps.toolkit.featureforms.internal.editor.ModalSheet
import com.arcgismaps.toolkit.featureforms.internal.navigation.FeatureFormNavHost
import com.arcgismaps.toolkit.featureforms.internal.navigation.FormNavigationDirection
import com.arcgismaps.toolkit.featureforms.internal.screens.shouldEnableTopBar
import com.arcgismaps.toolkit.featureforms.internal.utils.FeatureFormDialog
import com.arcgismaps.toolkit.featureforms.theme.FeatureFormColorScheme
import com.arcgismaps.toolkit.featureforms.theme.FeatureFormDefaults
import com.arcgismaps.toolkit.featureforms.theme.FeatureFormTheme
import com.arcgismaps.toolkit.featureforms.theme.FeatureFormTypography
import com.arcgismaps.utilitynetworks.UtilityAssetType
import com.arcgismaps.utilitynetworks.UtilityAssociation
import com.arcgismaps.utilitynetworks.UtilityAssociationGroupResult
import com.arcgismaps.utilitynetworks.UtilityAssociationResult
import com.arcgismaps.utilitynetworks.UtilityAssociationsFilter
import com.arcgismaps.utilitynetworks.UtilityAssociationsFilterResult

/**
 * Defines the visibility behavior of validation errors in a [FeatureForm].
 *
 * @since 200.4.0
 */
@Immutable
public sealed class ValidationErrorVisibility {

    /**
     * Indicates that the validation errors are only visible for editable fields that have
     * received focus.
     */
    public object Automatic : ValidationErrorVisibility()

    /**
     * Indicates the validation is run for all the editable fields regardless of their focus state,
     * and any errors are shown.
     */
    public object Visible : ValidationErrorVisibility()
}

/**
 * Indicates an event that occurs during the editing of a feature form.
 *
 * @since 200.8.0
 */
public abstract class FeatureFormEditingEvent private constructor() {

    /**
     * Indicates that the edits have been discarded on the [featureForm].
     *
     * @param featureForm The [FeatureForm] that was edited.
     * @param willNavigate Indicates if the form will navigate to another screen after discarding the edits.
     * @since 200.8.0
     */
    public data class DiscardedEdits(
        @Deprecated(
            message = "This parameter is not applicable. Use [FeatureFormState.featureForms]" +
                "to get the feature form(s) that were discarded. This parameter will be removed in " +
                "a future release.",
            level = DeprecationLevel.WARNING
        )
        val featureForm: FeatureForm,
        @Deprecated(
            message = "This parameter is no longer applicable. It will be removed in a future release",
            level = DeprecationLevel.WARNING
        )
        val willNavigate: Boolean
    ) : FeatureFormEditingEvent()

    /**
     * Indicates that the edits have been saved successfully on the [featureForm].
     *
     * @param featureForm The [FeatureForm] that was edited.
     * @param willNavigate Indicates if the form will navigate to another screen after saving the edits.
     * @since 200.8.0
     */
    public data class SavedEdits(
        @Deprecated(
            message = "This parameter is not applicable. Use [FeatureFormState.featureForms]" +
                "to get the feature form(s) that were saved. This parameter will be removed in a" +
                "future release.",
            level = DeprecationLevel.WARNING
        )
        val featureForm: FeatureForm,
        @Deprecated(
            message = "This parameter is no longer applicable. It will be removed in a future release",
            level = DeprecationLevel.WARNING
        )
        val willNavigate: Boolean
    ) : FeatureFormEditingEvent()

    /**
     * Indicates that there was an error while edits were being saved.
     *
     * @param error The associated error
     * @since 300.3.0
     */
    public data class FailedEdits(
        val error: Throwable
    ) : FeatureFormEditingEvent()
}

/**
 * Indicates the navigation route within a [FeatureForm] when dealing with [UtilityAssociation]s.
 *
 * @since 300.0.0
 */
public sealed class FeatureFormNavigationRoute {

    /**
     * Indicates the route for the main [FeatureForm] screen. The associated [FeatureForm] can be
     * obtained from the [FeatureFormState.activeFeatureForm] property.
     *
     * @since 300.0.0
     */
    public data object Form : FeatureFormNavigationRoute()

    /**
     * Indicates the route for [UtilityAssociationsFilterResult] screen.
     *
     * @param element The [UtilityAssociationsFormElement] associated with the filter result.
     * @param filterResult The selected [UtilityAssociationsFilterResult].
     *
     * @since 300.0.0
     */
    public data class AssociationsFilterResult(
        val element: UtilityAssociationsFormElement,
        val filterResult: UtilityAssociationsFilterResult
    ) : FeatureFormNavigationRoute()

    /**
     * Indicates the route for [UtilityAssociationGroupResult] screen.
     *
     * @param element The [UtilityAssociationsFormElement] associated with the group result.
     * @param filter The selected [UtilityAssociationsFilter].
     * @param groupResult The selected [UtilityAssociationGroupResult].
     *
     * @since 300.0.0
     */
    public data class AssociationGroupResult(
        val element: UtilityAssociationsFormElement,
        val filter: UtilityAssociationsFilter,
        val groupResult: UtilityAssociationGroupResult
    ) : FeatureFormNavigationRoute()

    /**
     * Indicates the route for [UtilityAssociationResult] details screen.
     *
     * @param element The [UtilityAssociationsFormElement] associated with the association result.
     * @param result The selected [UtilityAssociationResult].
     *
     * @since 300.0.0
     */
    public data class AssociationResult(
        val element: UtilityAssociationsFormElement,
        val result: UtilityAssociationResult
    ) : FeatureFormNavigationRoute()

    /**
     * Indicates the route for selecting a [UtilityAssociationFeatureSource] when adding a new
     * association.
     *
     * @param element The [UtilityAssociationsFormElement] where the association is being added.
     * @param filter The selected [UtilityAssociationsFilter].
     *
     * @since 300.0.0
     */
    public data class SelectAssociationFeatureSource(
        val element: UtilityAssociationsFormElement,
        val filter: UtilityAssociationsFilter
    ) : FeatureFormNavigationRoute()

    /**
     * Indicates the route for selecting a [UtilityAssetType] from a [UtilityAssociationFeatureSource]
     * when adding a new association.
     *
     * @param element The [UtilityAssociationsFormElement] where the association is being added.
     * @param filter The selected [UtilityAssociationsFilter].
     * @param featureSource The selected [UtilityAssociationFeatureSource].
     *
     * @since 300.0.0
     */
    public data class SelectUtilityAssetType(
        val element: UtilityAssociationsFormElement,
        val filter: UtilityAssociationsFilter,
        val featureSource: UtilityAssociationFeatureSource
    ) : FeatureFormNavigationRoute()

    /**
     * Indicates the route for selecting a [UtilityAssociationFeatureCandidate] from a
     * [UtilityAssetType] when adding a new association.
     *
     * @param element The [UtilityAssociationsFormElement] where the association is being added.
     * @param filter The selected [UtilityAssociationsFilter].
     * @param featureSource The selected [UtilityAssociationFeatureSource] the asset type belongs to.
     * @param assetType The selected [UtilityAssetType].
     *
     * @since 300.0.0
     */
    public data class SelectAssociationFeatureCandidate(
        val element: UtilityAssociationsFormElement,
        val filter: UtilityAssociationsFilter,
        val featureSource: UtilityAssociationFeatureSource,
        val assetType: UtilityAssetType
    ) : FeatureFormNavigationRoute()

    /**
     * Indicates the route for creating a new association with the selected
     * [UtilityAssociationFeatureCandidate].
     *
     * @param element The [UtilityAssociationsFormElement] where the association is being added.
     * @param filter The selected [UtilityAssociationsFilter].
     * @param featureSource The selected [UtilityAssociationFeatureSource] the candidate belongs to.
     * @param candidate The selected [UtilityAssociationFeatureCandidate].
     *
     * @since 300.0.0
     */
    public data class CreateAssociation(
        val element: UtilityAssociationsFormElement,
        val filter: UtilityAssociationsFilter,
        val featureSource: UtilityAssociationFeatureSource,
        val candidate: UtilityAssociationFeatureCandidate
    ) : FeatureFormNavigationRoute()
}

/**
 * A composable Form toolkit component that enables users to edit field values of features in a
 * layer using a [FeatureForm] that has been configured externally. Forms may be configured in the [Web Map Viewer](https://www.arcgis.com/home/webmap/viewer.html)
 * or [Fields Maps Designer](https://www.arcgis.com/apps/fieldmaps/)) and can be obtained from either
 * an `ArcGISFeature`, `ArcGISFeatureTable`, `FeatureLayer` or `SubtypeSublayer`.
 *
 * The [FeatureForm] component supports the following [FormElement] types as part of its configuration.
 * - [AttachmentsFormElement]
 * - [FieldFormElement] with the following [FormInput] types -
 *     * [BarcodeScannerFormInput]
 *     * [com.arcgismaps.mapping.featureforms.ComboBoxFormInput]
 *     * [com.arcgismaps.mapping.featureforms.DateTimePickerFormInput]
 *     * [com.arcgismaps.mapping.featureforms.RadioButtonsFormInput]
 *     * [com.arcgismaps.mapping.featureforms.SwitchFormInput]
 *     * [com.arcgismaps.mapping.featureforms.TextAreaFormInput]
 *     * [com.arcgismaps.mapping.featureforms.TextBoxFormInput]
 * - [GroupFormElement]
 * - [TextFormElement]
 * - [UtilityAssociationsFormElement]
 *
 * If there are any edits on the current [FeatureForm] as indicated by [FeatureForm.hasEdits] and
 * the [showFormActions] is true, an action bar is displayed at the top of the form with save and
 * discard buttons. The save button will save the edits using [FeatureForm.finishEditing] and the
 * discard button will discard the edits using [FeatureForm.discardEdits]. The save or discard
 * actions will also trigger the [onEditingEvent] callback with the appropriate event type.
 *
 * If you are providing your own save and discard buttons, be sure to use the [FeatureFormState.discardEdits]
 * to discard the edits. This will ensure the data and attachments in the form are updated correctly.
 *
 * The Form is visible as long as it is part of the composition hierarchy. In order to let the user
 * dismiss the Form, the implementation of [onDismiss] should contain a way to remove the form from
 * the composition hierarchy. If the form has edits when the close icon is clicked, the user will be
 * prompted to save or discard the edits before the callback is invoked. The callback is also not
 * invoked if there are validation errors in the form.
 *
 * For any elements of input type [BarcodeScannerFormInput], a default barcode scanner based on MLKit
 * is provided. The scanner requires the [Manifest.permission.CAMERA] permission to be granted.
 * A callback is also provided via the [onBarcodeButtonClick] parameter, which is invoked with
 * the [FieldFormElement] when its barcode accessory is clicked. This can be used to provide a custom
 * barcode scanning experience. Simply call [FieldFormElement.updateValue] with the scanned barcode
 * value to update the field value.
 *
 * Capturing photo or video attachments requires [Manifest.permission.CAMERA]. Capturing audio
 * attachments requires [Manifest.permission.RECORD_AUDIO]. Capture options whose required permission
 * has not been granted are disabled.
 *
 * If any [UtilityAssociationsFormElement] is part of the [FeatureForm.elements] collection, the
 * Form will display [UtilityAssociation]s that are associated with the selected feature and allow
 * the user to navigate to the associated feature on the other end of the association. The Android
 * system's back action can be used to navigate back to the previous [FeatureForm] screen. The
 * [FeatureFormState.activeFeatureForm] will be updated when the user navigates forward or back
 * through the associations. Navigation is always enabled, even when forms have unsaved edits.
 * Edits are retained across forms using [com.arcgismaps.mapping.featureforms.FeatureFormGroup].
 * [UtilityAssociation]s can also be created or deleted when the
 * [UtilityAssociationsFormElement.isEditable] property is true.
 *
 * The colors and typography for the Form can use customized using [FeatureFormColorScheme] and
 * [FeatureFormTypography]. This customization is built on top of [MaterialTheme].
 * If a custom color is specified in both the color scheme and the typography, the color from the
 * color scheme will take precedence and will be merged with the text style, if one is provided.
 *
 * @param featureFormState the [FeatureFormState] object that contains the state of the form.
 * @param modifier the modifier to apply to this layout.
 * @param showCloseIcon Indicates if the close icon should be displayed. If true, the [onDismiss]
 * callback will be invoked when the close icon is clicked. Default is true.
 * @param showFormActions Indicates if the form actions (save and discard buttons) should be displayed.
 * Default is true.
 * @param isNavigationEnabled Deprecated and ignored. Navigation between feature forms via utility
 * network associations is always enabled, even with unsaved edits. Use the overload without this
 * parameter.
 * @param validationErrorVisibility The [ValidationErrorVisibility] that determines the behavior of
 * when the validation errors are visible. Default is [ValidationErrorVisibility.Automatic] which
 * indicates errors are only visible once the respective field gains focus.
 * @param onBarcodeButtonClick A callback that is invoked when the barcode accessory is clicked.
 * The callback is invoked with the [FieldFormElement] that has the barcode accessory. If null, the
 * default barcode scanner is used.
 * @param onShowOnMapRequest A callback that is invoked when a request to highlight a feature is made.
 * Invoked when the locate icon is tapped on a [UtilityAssociationFeatureCandidate] inside a
 * [UtilityAssociationsFormElement] during new association candidate selection. This can be used to
 * highlight the feature in the map view, helping visually confirm the correct feature to associate.
 * Note that this in only invoked for spatial features that have a geometry.
 * @param onDismiss A callback that is invoked when the close icon is visible and is clicked.
 * @param onEditingEvent A callback that is invoked when an editing event occurs in the form. This
 * is triggered when the edits are saved or discarded using the save or discard buttons, respectively.
 * @param onNavigationEvent A callback that is invoked when a navigation event occurs in the form.
 * This is triggered when the user navigates to different screens within the form, currently when
 * dealing with [UtilityAssociation]s. The specific [FeatureFormNavigationRoute] is provided which
 * contains the relevant data for the route.
 * @param colorScheme The [FeatureFormColorScheme] to use for the FeatureForm.
 * @param typography The [FeatureFormTypography] to use for the FeatureForm.
 *
 * @since 200.8.0
 */
@Deprecated(
    message = "isNavigationEnabled is no longer honored. FeatureFormGroup supports navigation " +
        "between feature forms via utility network associations, even with unsaved edits. " +
        "Use the FeatureForm overload without isNavigationEnabled.",
    replaceWith = ReplaceWith(
        expression = "FeatureForm(featureFormState = featureFormState, modifier = modifier, " +
            "showCloseIcon = showCloseIcon, showFormActions = showFormActions, " +
            "validationErrorVisibility = validationErrorVisibility, " +
            "onBarcodeButtonClick = onBarcodeButtonClick, onShowOnMapRequest = onShowOnMapRequest, " +
            "onDismiss = onDismiss, onEditingEvent = onEditingEvent, " +
            "onNavigationEvent = onNavigationEvent, colorScheme = colorScheme, typography = typography)",
        imports = ["com.arcgismaps.toolkit.featureforms.FeatureForm"]
    ),
    level = DeprecationLevel.WARNING
)
@Suppress("UNUSED_PARAMETER")
@Composable
public fun FeatureForm(
    featureFormState: FeatureFormState,
    modifier: Modifier = Modifier,
    showCloseIcon: Boolean = true,
    showFormActions: Boolean = true,
    isNavigationEnabled: Boolean = true,
    validationErrorVisibility: ValidationErrorVisibility = ValidationErrorVisibility.Automatic,
    onBarcodeButtonClick: ((FieldFormElement) -> Unit)? = null,
    onShowOnMapRequest: (ArcGISFeature) -> Unit = {},
    onDismiss: () -> Unit = {},
    onEditingEvent: (FeatureFormEditingEvent) -> Unit = {},
    onNavigationEvent: (FeatureFormNavigationRoute) -> Unit = {},
    colorScheme: FeatureFormColorScheme = FeatureFormDefaults.colorScheme(),
    typography: FeatureFormTypography = FeatureFormDefaults.typography(),
) {
    FeatureForm(
        featureFormState = featureFormState,
        modifier = modifier,
        showCloseIcon = showCloseIcon,
        showFormActions = showFormActions,
        validationErrorVisibility = validationErrorVisibility,
        onBarcodeButtonClick = onBarcodeButtonClick,
        onShowOnMapRequest = onShowOnMapRequest,
        onDismiss = onDismiss,
        onEditingEvent = onEditingEvent,
        onNavigationEvent = onNavigationEvent,
        colorScheme = colorScheme,
        typography = typography
    )
}

/**
 * A composable Form toolkit component that enables users to edit field values of features in a
 * layer using a [FeatureForm] that has been configured externally. Forms may be configured in the [Web Map Viewer](https://www.arcgis.com/home/webmap/viewer.html)
 * or [Fields Maps Designer](https://www.arcgis.com/apps/fieldmaps/)) and can be obtained from either
 * an `ArcGISFeature`, `ArcGISFeatureTable`, `FeatureLayer` or `SubtypeSublayer`.
 *
 * The [FeatureForm] component supports the following [FormElement] types as part of its configuration.
 * - [AttachmentsFormElement]
 * - [FieldFormElement] with the following [FormInput] types -
 *     * [BarcodeScannerFormInput]
 *     * [com.arcgismaps.mapping.featureforms.ComboBoxFormInput]
 *     * [com.arcgismaps.mapping.featureforms.DateTimePickerFormInput]
 *     * [com.arcgismaps.mapping.featureforms.RadioButtonsFormInput]
 *     * [com.arcgismaps.mapping.featureforms.SwitchFormInput]
 *     * [com.arcgismaps.mapping.featureforms.TextAreaFormInput]
 *     * [com.arcgismaps.mapping.featureforms.TextBoxFormInput]
 * - [GroupFormElement]
 * - [TextFormElement]
 * - [UtilityAssociationsFormElement]
 *
 * If there are any edits on the current [FeatureForm] as indicated by [FeatureForm.hasEdits] and
 * the [showFormActions] is true, an action bar is displayed at the top of the form with save and
 * discard buttons. The save button will save the edits using [FeatureForm.finishEditing] and the
 * discard button will discard the edits using [FeatureForm.discardEdits]. The save or discard
 * actions will also trigger the [onEditingEvent] callback with the appropriate event type.
 *
 * If you are providing your own save and discard buttons, be sure to use the [FeatureFormState.discardEdits]
 * to discard the edits. This will ensure the data and attachments in the form are updated correctly.
 *
 * The Form is visible as long as it is part of the composition hierarchy. In order to let the user
 * dismiss the Form, the implementation of [onDismiss] should contain a way to remove the form from
 * the composition hierarchy. If the form has edits when the close icon is clicked, the user will be
 * prompted to save or discard the edits before the callback is invoked. The callback is also not
 * invoked if there are validation errors in the form.
 *
 * For any elements of input type [BarcodeScannerFormInput], a default barcode scanner based on MLKit
 * is provided. The scanner requires the [Manifest.permission.CAMERA] permission to be granted.
 * A callback is also provided via the [onBarcodeButtonClick] parameter, which is invoked with
 * the [FieldFormElement] when its barcode accessory is clicked. This can be used to provide a custom
 * barcode scanning experience. Simply call [FieldFormElement.updateValue] with the scanned barcode
 * value to update the field value.
 *
 * Capturing photo or video attachments requires [Manifest.permission.CAMERA]. Capturing audio
 * attachments requires [Manifest.permission.RECORD_AUDIO]. Capture options whose required permission
 * has not been granted are disabled.
 *
 * If any [UtilityAssociationsFormElement] is part of the [FeatureForm.elements] collection, the
 * Form will display [UtilityAssociation]s that are associated with the selected feature and allow
 * the user to navigate to the associated feature on the other end of the association. The Android
 * system's back action can be used to navigate back to the previous [FeatureForm] screen. The
 * [FeatureFormState.activeFeatureForm] will be updated when the user navigates forward or back
 * through the associations. Navigation is always enabled, even when forms have unsaved edits.
 * Edits are retained across forms using [com.arcgismaps.mapping.featureforms.FeatureFormGroup].
 * [UtilityAssociation]s can also be created or deleted when the
 * [UtilityAssociationsFormElement.isEditable] property is true.
 *
 * The colors and typography for the Form can use customized using [FeatureFormColorScheme] and
 * [FeatureFormTypography]. This customization is built on top of [MaterialTheme].
 * If a custom color is specified in both the color scheme and the typography, the color from the
 * color scheme will take precedence and will be merged with the text style, if one is provided.
 *
 * @param featureFormState the [FeatureFormState] object that contains the state of the form.
 * @param modifier the modifier to apply to this layout.
 * @param showCloseIcon Indicates if the close icon should be displayed. If true, the [onDismiss]
 * callback will be invoked when the close icon is clicked. Default is true.
 * @param showFormActions Indicates if the form actions (save and discard buttons) should be displayed.
 * Default is true.
 * @param validationErrorVisibility The [ValidationErrorVisibility] that determines the behavior of
 * when the validation errors are visible. Default is [ValidationErrorVisibility.Automatic] which
 * indicates errors are only visible once the respective field gains focus.
 * @param onBarcodeButtonClick A callback that is invoked when the barcode accessory is clicked.
 * The callback is invoked with the [FieldFormElement] that has the barcode accessory. If null, the
 * default barcode scanner is used.
 * @param onShowOnMapRequest A callback that is invoked when a request to highlight a feature is made.
 * Invoked when the locate icon is tapped on a [UtilityAssociationFeatureCandidate] inside a
 * [UtilityAssociationsFormElement] during new association candidate selection. This can be used to
 * highlight the feature in the map view, helping visually confirm the correct feature to associate.
 * Note that this in only invoked for spatial features that have a geometry.
 * @param onDismiss A callback that is invoked when the close icon is visible and is clicked. The form
 * can be removed from the composition using this. Note that no edits are discarded on the
 * [FeatureFormState] as part of this callback. Use [FeatureFormState.discardEdits] to discard edits,
 * if required.
 * @param onEditingEvent A callback that is invoked when an editing event occurs in the form. This
 * is triggered when the edits are saved or discarded using the save or discard buttons, respectively.
 * @param onNavigationEvent A callback that is invoked when a navigation event occurs in the form.
 * This is triggered when the user navigates to different screens within the form, currently when
 * dealing with [UtilityAssociation]s. The specific [FeatureFormNavigationRoute] is provided which
 * contains the relevant data for the route.
 * @param colorScheme The [FeatureFormColorScheme] to use for the FeatureForm.
 * @param typography The [FeatureFormTypography] to use for the FeatureForm.
 *
 * @since 300.3.0
 */
@Composable
public fun FeatureForm(
    featureFormState: FeatureFormState,
    modifier: Modifier = Modifier,
    showCloseIcon: Boolean = true,
    showFormActions: Boolean = true,
    validationErrorVisibility: ValidationErrorVisibility = ValidationErrorVisibility.Automatic,
    onBarcodeButtonClick: ((FieldFormElement) -> Unit)? = null,
    onShowOnMapRequest: (ArcGISFeature) -> Unit = {},
    onDismiss: () -> Unit = {},
    onEditingEvent: (FeatureFormEditingEvent) -> Unit = {},
    onNavigationEvent: (FeatureFormNavigationRoute) -> Unit = {},
    colorScheme: FeatureFormColorScheme = FeatureFormDefaults.colorScheme(),
    typography: FeatureFormTypography = FeatureFormDefaults.typography(),
) {
    val state by rememberUpdatedState(featureFormState)
    val currentOnEditingEvent by rememberUpdatedState(onEditingEvent)
    val currentOnNavigationEvent by rememberUpdatedState(onNavigationEvent)
    val navController = rememberNavController(state)
    val focusManager = LocalFocusManager.current
    // Get the current back stack entry as state
    val backStackEntry by navController.currentBackStackEntryAsState()
    // Track if the content has a back stack entry.
    var contentHasBackStack by rememberSaveable {
        mutableStateOf(false)
    }
    // Get the form data for the active entry (destination) in the back stack
    val formData = remember(backStackEntry) { state.getActiveFormStateData() }

    Box(modifier = modifier) {
        FeatureFormLayout(
            topBar = {
                val isDialogDestination = backStackEntry?.destination is FloatingWindow
                // Track if there is a back stack entry
                val hasBackStack = if (isDialogDestination) {
                    contentHasBackStack
                } else {
                    navController.previousBackStackEntry != null
                }
                SideEffect {
                    // update the retained value only for regular content destinations.
                    // A dialog's own previous entry must not alter it.
                    if (!isDialogDestination) {
                        contentHasBackStack = hasBackStack
                    }
                }
                FeatureFormTopBar(
                    isVisible = backStackEntry?.shouldEnableTopBar() == true,
                    state = state,
                    hasBackStack = contentHasBackStack,
                    showCloseIcon = showCloseIcon,
                    showFormActions = showFormActions,
                    onBack = {
                        backStackEntry?.let(state::popBackStack)
                    },
                    onSave = {
                        focusManager.clearFocus()
                        state.save()
                    },
                    onDismiss = onDismiss,
                    onShowOverview = {
                        state.showOverview(true)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            },
            content = {
                FeatureFormNavHost(
                    navController = navController,
                    state = state,
                    validationErrorVisibility = validationErrorVisibility,
                    onBarcodeButtonClick = onBarcodeButtonClick,
                    onShowOnMapRequest = onShowOnMapRequest,
                    onNavigationEvent = currentOnNavigationEvent,
                    modifier = Modifier.fillMaxSize()
                )
            },
            modifier = Modifier.fillMaxSize(),
            colorScheme = colorScheme,
            typography = typography
        )
        ModalSheet(
            visibilityProvider = { state.showOverview },
            onDismiss = {
                state.showOverview(false)
            }
        ) {
            ManagerOverview(
                state = state,
                editable = false,
                modifier = Modifier.fillMaxSize(),
                showCloseIcon = showCloseIcon,
                showFormActions = showFormActions,
                onShowOnMapRequest = onShowOnMapRequest,
                onDismiss = {
                    // dismiss the overview page
                    state.showOverview(false)
                },
                onClose = onDismiss,
                onSave = {
                    state.save()
                },
                onNavigateToForm = { stateData ->
                    backStackEntry?.let { entry ->
                        state.navigateToForm(
                            backStackEntry = entry,
                            formStateData = stateData,
                            direction = FormNavigationDirection.Default
                        )
                    }
                    state.showOverview(false)
                },
                onRemoveForm = { TODO() }
            )
        }
    }

    // Dialogs
    FeatureFormDialog(states = formData.stateCollection)

    SavingEditsDialog(
        onDismissRequest = state::resetSavedEditsState,
        state = state.saveEditsState
    )

    // Clear the navigation callbacks when the composition is disposed to avoid memory leaks
    DisposableEffect(state, navController) {
        state.setNavigationCallback { route ->
            navController.navigate(route)
        }
        state.setNavigationPopupToCallback { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.id) {
                    inclusive = true
                }
            }
        }
        state.setNavigateBack {
            navController.navigateUp()
        }
        onDispose {
            // Clear the navigation actions when the composition is disposed
            state.setNavigationCallback(null)
            state.setNavigationPopupToCallback(null)
            state.setNavigateBack(null)
        }
    }

    // Observe and emit editing events from the FeatureFormState to the onEditingEvent callback
    LaunchedEffect(state.editingEvent) {
        state.editingEvent.collect { event ->
            currentOnEditingEvent(event)
        }
    }

    // Handle the Android system back action to navigate back in the form's navigation stack
    BackHandler(contentHasBackStack) {
        backStackEntry?.let(state::popBackStack)
    }
}

@Composable
internal fun FeatureFormLayout(
    topBar: (@Composable ColumnScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    colorScheme: FeatureFormColorScheme,
    typography: FeatureFormTypography
) {
    FeatureFormTheme(
        colorScheme = colorScheme,
        typography = typography
    ) {
        Column(modifier = modifier) {
            topBar?.invoke(this)
            content()
        }
    }
}

@Composable
internal fun rememberNavController(vararg inputs: Any): NavHostController {
    val context = LocalContext.current
    rememberNavController()
    return rememberSaveable(
        inputs = inputs, saver = Saver(
            save = { it.saveState() },
            restore = { createNavController(context).apply { restoreState(it) } }
        )) {
        createNavController(context)
    }
}

private fun createNavController(context: Context): NavHostController {
    return NavHostController(context).apply {
        navigatorProvider.addNavigator(ComposeNavigator())
        navigatorProvider.addNavigator(DialogNavigator())
    }
}
