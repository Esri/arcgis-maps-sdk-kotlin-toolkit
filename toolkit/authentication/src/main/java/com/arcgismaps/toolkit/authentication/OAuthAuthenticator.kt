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

package com.arcgismaps.toolkit.authentication

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.arcgismaps.httpcore.authentication.OAuthUserSignIn

private const val DEFAULT_REDIRECT_URI = "urn:ietf:wg:oauth:2.0:oob"

/**
 * Launches the configured browser flow and processes the result.
 *
 * @see AuthenticationActivity
 * @param oAuthPendingSignIn the [OAuthUserSignIn] pending completion.
 * @param authenticatorState an [AuthenticatorState].
 * @param onPendingOAuthUserSignIn if not null, this will be called when an OAuth challenge is pending
 * and the browser should be launched. Use this if you wish to handle OAuth challenges from your own
 * activity rather than using the [AuthenticationActivity].
 * @since 200.2.0
 */
@Composable
internal fun OAuthAuthenticator(
    oAuthPendingSignIn: OAuthUserSignIn,
    authenticatorState: AuthenticatorState,
    onPendingOAuthUserSignIn: ((OAuthUserSignIn) -> Unit)?,
) {
    if (oAuthPendingSignIn.oAuthUserConfiguration.redirectUrl == DEFAULT_REDIRECT_URI) {
        OAuthWebView(oAuthPendingSignIn, authenticatorState)
    } else {
        // Avoid relaunching the browser after recomposition or activity recreation.
        var didLaunch by rememberSaveable(oAuthPendingSignIn.hashCode().toString()) { mutableStateOf(false) }
        val launcher =
            rememberLauncherForActivityResult(
                contract = AuthenticationActivity.OAuthUserSignInContract(authenticatorState.useAuthTabForOAuth)
            ) { signInResult ->
                when (signInResult) {
                    is AuthenticationActivity.OAuthUserSignInResult.Success -> {
                        AuthenticationDiagnostics.info("OAuth browser -> SDK: redirect received; handing to SDK, not yet authenticated")
                        oAuthPendingSignIn.complete(signInResult.redirectUri)
                    }
                    is AuthenticationActivity.OAuthUserSignInResult.Failure -> {
                        AuthenticationDiagnostics.error(
                            "OAuth browser -> SDK: failure; canceling sign-in, errorType=${signInResult.exception.javaClass.simpleName}"
                        )
                        oAuthPendingSignIn.cancel(signInResult.exception)
                    }
                    is AuthenticationActivity.OAuthUserSignInResult.Canceled -> {
                        AuthenticationDiagnostics.info("OAuth browser -> SDK: canceled; canceling sign-in")
                        oAuthPendingSignIn.cancel()
                    }
                }
            }
        if (!didLaunch) {
            didLaunch = true
            if (onPendingOAuthUserSignIn != null) {
                SideEffect {
                    AuthenticationDiagnostics.info("OAuth handoff: Toolkit -> app browser challenge callback")
                    onPendingOAuthUserSignIn.invoke(oAuthPendingSignIn)
                }
            } else {
                SideEffect {
                    AuthenticationDiagnostics.info(
                        "OAuth handoff: Toolkit -> AuthenticationActivity, " +
                            "browser=${if (authenticatorState.useAuthTabForOAuth) "Auth Tab" else "Custom Tab"}, " +
                            "ephemeral=${oAuthPendingSignIn.oAuthUserConfiguration.preferPrivateWebBrowserSession}"
                    )
                    launcher.launch(oAuthPendingSignIn)
                }
            }
        }
    }
}
