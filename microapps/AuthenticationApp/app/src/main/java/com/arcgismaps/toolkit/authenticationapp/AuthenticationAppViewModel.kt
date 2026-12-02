/*
 *
 *  Copyright 2023 Esri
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

package com.arcgismaps.toolkit.authenticationapp

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arcgismaps.ArcGISEnvironment
import com.arcgismaps.exceptions.ArcGISException
import com.arcgismaps.exceptions.NetworkAuthenticationException
import com.arcgismaps.exceptions.ServiceException
import com.arcgismaps.httpcore.authentication.ArcGISAuthenticationChallengeHandler
import com.arcgismaps.httpcore.authentication.ArcGISAuthenticationChallengeResponse
import com.arcgismaps.httpcore.authentication.OAuthUserConfiguration
import com.arcgismaps.portal.Portal
import com.arcgismaps.toolkit.authentication.AuthenticationDiagnostics
import com.arcgismaps.toolkit.authentication.AuthenticatorState
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

class AuthenticationAppViewModel(application: Application) : AndroidViewModel(application) {

    private val previousArcGISChallengeHandler =
        ArcGISEnvironment.authenticationManager.arcGISAuthenticationChallengeHandler
    val authenticatorState: AuthenticatorState = AuthenticatorState(setAsArcGISAuthenticationChallengeHandler = false)
    private val loadAttemptCounter = AtomicInteger()
    private val challengeCounter = AtomicInteger()
    private val loggingArcGISChallengeHandler = ArcGISAuthenticationChallengeHandler { challenge ->
        val attempt = loadAttemptCounter.get()
        val challengeId = challengeCounter.incrementAndGet()
        val prefix = "attempt=$attempt challenge=$challengeId"
        val startedAt = SystemClock.elapsedRealtime()
        val matchesOAuthConfiguration = authenticatorState.oAuthUserConfigurations.any {
            it.canBeUsedForUrl(challenge.requestUrl)
        }
        AuthenticationDiagnostics.info(
            "$prefix received: type=${challenge.type}, previousFailures=${challenge.previousFailureCount}, " +
                "oauthConfigurationMatches=$matchesOAuthConfiguration, cause=${challenge.cause.diagnosticSummary()}"
        )
        AuthenticationDiagnostics.info("$prefix handoff: SDK -> Toolkit AuthenticatorState")
        try {
            val response = authenticatorState.handleArcGISAuthenticationChallenge(challenge)
            val resultMessage = "$prefix Toolkit -> SDK: response=${response.javaClass.simpleName}, " +
                "elapsedMs=${SystemClock.elapsedRealtime() - startedAt}"
            when (response) {
                is ArcGISAuthenticationChallengeResponse.ContinueWithCredential ->
                    AuthenticationDiagnostics.info("$resultMessage, credentialType=${response.credential.javaClass.simpleName}")
                is ArcGISAuthenticationChallengeResponse.ContinueAndFailWithError ->
                    AuthenticationDiagnostics.error("$resultMessage, error=${response.error.diagnosticSummary()}")
                ArcGISAuthenticationChallengeResponse.ContinueAndFail ->
                    AuthenticationDiagnostics.error("$resultMessage, originalError=${challenge.cause.diagnosticSummary()}")
                ArcGISAuthenticationChallengeResponse.Cancel -> AuthenticationDiagnostics.info(resultMessage)
            }
            response
        } catch (cancellation: CancellationException) {
            AuthenticationDiagnostics.info("$prefix handler coroutine canceled; propagating cancellation")
            throw cancellation
        }
    }

    private val noPortalInfoText = application.getString(R.string.no_portal_info)
    private val startInfoText = application.getString(R.string.start_info_text)
    private val missingPortalUrlText = application.getString(R.string.missing_portal_url)
    private val missingOAuthConfigurationText = application.getString(R.string.missing_oauth_configuration)
    private val arcGISUrl = ""
    private val oAuthClientId = ""
    private val oAuthRedirectUri = ""
    private val oAuthUserConfiguration: OAuthUserConfiguration
        get() = OAuthUserConfiguration(
            url.value,
            oAuthClientId,
            oAuthRedirectUri,
            preferPrivateWebBrowserSession = preferPrivateBrowsing.value
        )

    private val _infoText: MutableStateFlow<String> = MutableStateFlow(startInfoText)
    val infoText: StateFlow<String> = _infoText.asStateFlow()

    private val _isLoading: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _useOAuth: MutableStateFlow<Boolean> = MutableStateFlow(true)
    val useOAuth: StateFlow<Boolean> = _useOAuth.asStateFlow()
    fun setUseOAuth(shouldUseOAuth: Boolean) { _useOAuth.value = shouldUseOAuth }

    private val _useAuthTab = MutableStateFlow(false)
    val useAuthTab: StateFlow<Boolean> = _useAuthTab.asStateFlow()
    fun setUseAuthTab(value: Boolean) { _useAuthTab.value = value }

    private val _preferPrivateBrowsing = MutableStateFlow(true)
    val preferPrivateBrowsing: StateFlow<Boolean> = _preferPrivateBrowsing.asStateFlow()
    fun setPreferPrivateBrowsing(value: Boolean) { _preferPrivateBrowsing.value = value }

    private val _url: MutableStateFlow<String> = MutableStateFlow(arcGISUrl)
    val url: StateFlow<String> = _url.asStateFlow()
    fun setUrl(newUrl: String) { _url.value = newUrl }

    private val oAuthUserConfigurations: List<OAuthUserConfiguration>
        get() =
            if (useOAuth.value) {
                listOf(oAuthUserConfiguration)
            } else {
                emptyList()
            }

    init {
        ArcGISEnvironment.authenticationManager.arcGISAuthenticationChallengeHandler = loggingArcGISChallengeHandler
    }

    override fun onCleared() {
        val authenticationManager = ArcGISEnvironment.authenticationManager
        if (authenticationManager.arcGISAuthenticationChallengeHandler === loggingArcGISChallengeHandler) {
            authenticationManager.arcGISAuthenticationChallengeHandler = previousArcGISChallengeHandler
        }
        super.onCleared()
    }

    fun signOut() = viewModelScope.launch {
        _isLoading.value = true
        AuthenticationDiagnostics.info("Sign out requested")
        authenticatorState.signOut()
            .onFailure {
                AuthenticationDiagnostics.error("Sign out failed: ${it.diagnosticSummary()}")
                _infoText.value = it.toString()
            }
            .onSuccess { AuthenticationDiagnostics.info("Sign out completed") }
        _infoText.value = startInfoText
        _isLoading.value = false
    }

    public fun loadPortal() = viewModelScope.launch {
        val configurationError = when {
            url.value.isBlank() -> missingPortalUrlText
            useOAuth.value && (oAuthClientId.isBlank() || oAuthRedirectUri.isBlank()) ->
                missingOAuthConfigurationText
            else -> null
        }
        if (configurationError != null) {
            _infoText.value = configurationError
            AuthenticationDiagnostics.error(configurationError)
            return@launch
        }

        val attempt = loadAttemptCounter.incrementAndGet()
        val startedAt = SystemClock.elapsedRealtime()
        _isLoading.value = true
        authenticatorState.useAuthTabForOAuth = useAuthTab.value
        authenticatorState.oAuthUserConfigurations = oAuthUserConfigurations
        AuthenticationDiagnostics.info(
            "attempt=$attempt Load requested: oauth=${useOAuth.value}, browser=${if (useAuthTab.value) "Auth Tab" else "Custom Tab"}, " +
                "ephemeral=${preferPrivateBrowsing.value}"
        )
        val portal = Portal(url.value, Portal.Connection.Authenticated)
        portal.load().also {
            _isLoading.value = false
        }.onFailure {
            AuthenticationDiagnostics.error(
                "attempt=$attempt Portal load failed: elapsedMs=${SystemClock.elapsedRealtime() - startedAt}, " +
                    "error=${it.diagnosticSummary()}"
            )
            _infoText.value = it.toString()
        }.onSuccess {
            AuthenticationDiagnostics.info(
                "attempt=$attempt Portal load succeeded: elapsedMs=${SystemClock.elapsedRealtime() - startedAt}"
            )
            val text = portal.portalInfo?.let {
                val json = it.toJson()
                val jsonObject = JSONObject(json)
                jsonObject.toString(4)
            } ?: noPortalInfoText
            _infoText.value = text
        }
    }

    // Exception messages and stack traces can contain authorization URLs or credential values.
    private fun Throwable.diagnosticSummary(): String =
        generateSequence(this) { it.cause }.take(5).joinToString(" <- ") { error ->
            val code = when (error) {
                is ArcGISException -> " sdkCode=${error.errorCode}"
                is ServiceException -> " serviceCode=${error.code}"
                is NetworkAuthenticationException -> " httpStatus=${error.responseCode}"
                else -> ""
            }
            "${error.javaClass.simpleName}$code"
        }
}
