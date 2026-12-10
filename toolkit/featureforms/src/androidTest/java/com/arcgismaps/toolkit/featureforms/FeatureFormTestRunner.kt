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

import androidx.test.platform.app.InstrumentationRegistry
import com.arcgismaps.ArcGISEnvironment
import com.arcgismaps.data.ArcGISFeature
import com.arcgismaps.data.QueryParameters
import com.arcgismaps.mapping.ArcGISMap
import com.arcgismaps.mapping.featureforms.FeatureForm
import com.arcgismaps.mapping.layers.FeatureLayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before

abstract class FeatureFormTestRunner(private val uri: String, private val objectId: Long) {
    protected lateinit var featureForm: FeatureForm
        private set
    protected val scope = CoroutineScope(Dispatchers.Main)

    private val authenticationManager = ArcGISEnvironment.authenticationManager
    private val previousHandler = authenticationManager.arcGISAuthenticationChallengeHandler

    @Before
    fun loadFeatureForm() = runTest {
        ArcGISEnvironment.applicationContext = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        authenticationManager.arcGISAuthenticationChallengeHandler =
            FeatureFormsTestChallengeHandler(BuildConfig.webMapUser, BuildConfig.webMapPassword)

        val map = ArcGISMap(uri)
        map.load().getOrThrow()
        map.utilityNetworks.forEach { it.load().getOrThrow() }
        val layer = map.operationalLayers.first() as FeatureLayer
        layer.load().getOrThrow()
        val query = QueryParameters().apply { objectIds.add(objectId) }
        val feature = requireNotNull(layer.featureTable).queryFeatures(query).getOrThrow()
            .filterIsInstance<ArcGISFeature>().single()
        feature.load().getOrThrow()
        featureForm = FeatureForm(feature)
        featureForm.evaluateExpressions().getOrThrow()
    }

    @After
    fun releaseFeatureForm() {
        scope.cancel()
        authenticationManager.arcGISAuthenticationChallengeHandler = previousHandler
    }
}
