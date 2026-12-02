/*
 * Copyright 2025 Esri
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.arcgismaps.toolkit.authentication

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContract
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import com.arcgismaps.httpcore.authentication.OAuthUserSignIn

internal const val KEY_INTENT_EXTRA_URL = "KEY_INTENT_EXTRA_URL"
private const val KEY_INTENT_EXTRA_RESPONSE_URI = "KEY_INTENT_EXTRA_RESPONSE_URI"
private const val KEY_INTENT_EXTRA_PROMPT_TYPE = "KEY_INTENT_EXTRA_PROMPT_TYPE"
internal const val KEY_INTENT_EXTRA_PRIVATE_BROWSING = "KEY_INTENT_EXTRA_PRIVATE_BROWSING"
internal const val KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI = "KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI"
private const val KEY_INTENT_EXTRA_IAP_SIGN_OUT_RESPONSE = "KEY_INTENT_EXTRA_IAP_SIGN_OUT_RESPONSE"
internal const val KEY_INTENT_EXTRA_EXCEPTION_MESSAGE = "KEY_INTENT_EXTRA_EXCEPTION_MESSAGE"


internal const val RESULT_CODE_SUCCESS = 1
internal const val RESULT_CODE_CANCELED = 2

private const val VALUE_INTENT_EXTRA_PROMPT_TYPE_SIGN_OUT = "SIGN_OUT"
internal const val VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB = "Default browser does not support Custom Tabs."

/**
 * Handles OAuth sign-in and Identity-Aware Proxy (IAP) sign-in/sign-out flows by launching
 * a Custom Tab or Auth Tab for OAuth in this experimental branch and a Custom Tab for IAP.
 * OAuth browser selection is controlled by [AuthenticatorState.useAuthTabForOAuth].
 * The Auth Tab experiment requires browser support and does not fall back to Custom Tabs.
 * If Custom Tabs are not supported by the default browser,
 * sign-in will fail with an error of type [CustomTabsNotFoundException].
 *
 * This activity must be registered in the application's manifest.
 * Configuration depends on the app's requirements:
 *
 * 1. For authentication challenges where the Custom Tab redirects back to this activity:
 *    - Declare the activity with `launchMode="singleTop"` and include an `intent-filter`:
 *    ```
 *    <activity
 *    android:name="com.arcgismaps.toolkit.authentication.AuthenticationActivity"
 *    android:configChanges="keyboard|keyboardHidden|orientation|screenSize"
 *    android:exported="true"
 *    android:launchMode="singleTop" >
 *      <intent-filter>
 *        <action android:name="android.intent.action.VIEW" />
 *
 *        <category android:name="android.intent.category.DEFAULT" />
 *        <category android:name="android.intent.category.BROWSABLE" />
 *
 *        <data
 *          android:host="auth"
 *          android:scheme="my-ags-app" />
 *        </intent-filter>
 *    </activity>
 *    ```
 *
 * 2. If the redirect intent should be handled by another activity:
 *    - Remove the `AuthenticationActivity` from your app's manifest and put its intent filter on the activity that
 *    you wish to receive the redirect intent.
 *    - Set your activity's `launchMode` to `singleTop`, this must be done in order for OAuth or IAP redirect to work.
 *    ```xml
 *    <activity
 *        ...
 *        android:launchMode="singleTop"
 *        ... >
 *        <intent-filter>
 *            <action android:name="android.intent.action.VIEW" />
 *
 *            <category android:name="android.intent.category.DEFAULT" />
 *            <category android:name="android.intent.category.BROWSABLE" />
 *
 *            <data
 *                android:host="auth"
 *                android:scheme="my-ags-app" />
 *        </intent-filter>
 *        ...
 *    ```
 *    - Call the extension function `launchCustomTabs` in the lambda `onPendingBrowserAuthenticationChallenge` of the `Authenticator`, passing in the pending `BrowserAuthenticationChallenge`:
 *     ```kotlin
 *     DialogAuthenticator(
 *         authenticatorState = authenticatorState,
 *         onPendingBrowserAuthenticationChallenge = { pendingBrowserAuthenticationChallenge ->
 *             launchCustomTabs(pendingBrowserAuthenticationChallenge)
 *         }
 *     )
 *    ```
 *    - Handle the redirect in your app activity's `onNewIntent` and `onResume` overrides:
 *      - You can check if the `intent` was caused by an OAuth or IAP redirect because the `intent.data.toString()` will start with your OAuth or IAP configuration's redirect URI.
 *      - Currently, IAP sign-out does not redirect back to the app, so you will not receive an intent in `onNewIntent`.
 *        Instead, this will need to be handled in `onResume` when the Custom Tab is closed.
 *        See documentation of [AuthenticatorState.completeBrowserAuthenticationChallenge](https://developers.arcgis.com/kotlin/toolkit-api-reference/arcgis-maps-kotlin-toolkit/com.arcgismaps.toolkit.authentication/complete-browser-authentication-challenge.html)
 *        for more details.
 *    ```kotlin
 *    override fun onNewIntent(intent: Intent?) {
 *        super.onNewIntent(intent)
 *        intent?.data?.toString()?.let { redirectUri ->
 *            if (redirectUri.startsWith("your-redirect-uri")) {
 *                // This gets called when OAuth or IAP redirects back to the app.
 *                authenticationAppViewModel.authenticatorState.completeBrowserAuthenticationChallenge(intent)
 *            }
 *        }
 *    }
 *
 *    override fun onResume() {
 *        super.onResume()
 *        // This gets called when the Custom Tab is closed using the close button or the phone's back button, so we
 *        // pass null.
 *        if (viewModel.isCustomTabLaunched()) {
 *            authenticationAppViewModel.authenticatorState.completeBrowserAuthenticationChallenge(null)
 *        }
 *    }
 *    ```
 *    See [README.md](../README.md) for more details.
 * @since 200.8.0
 */
public class AuthenticationActivity internal constructor() : ComponentActivity() {

    private val authTabLauncher =
        AuthTabIntent.registerActivityResultLauncher(this, ::handleAuthTabResult)

    private val isAuthTabFlow: Boolean
        get() = intent.hasExtra(KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI)

    public override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isAuthTabFlow) {
            if (savedInstanceState == null) {
                launchAuthTab()
            }
            return
        }
        val url = intent.getStringExtra(KEY_INTENT_EXTRA_URL)
        url?.let {
            if (canDefaultBrowserLaunchCustomTabs()) {
                val preferPrivateWebBrowserSession = intent.getBooleanExtra(KEY_INTENT_EXTRA_PRIVATE_BROWSING, false)
                AuthenticationDiagnostics.info(
                    "Launching Custom Tab: ephemeral=$preferPrivateWebBrowserSession, restored=${savedInstanceState != null}"
                )
                launchCustomTabs(
                    authorizeUrl = it,
                    preferPrivateWebBrowserSession = preferPrivateWebBrowserSession
                )
            } else {
                finishWithError(VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB)
            }
        }
    }

    private fun launchAuthTab() {
        val url = intent.getStringExtra(KEY_INTENT_EXTRA_URL)
        val redirectUri = intent.getStringExtra(KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI)?.toUri()
        val redirectScheme = redirectUri?.scheme
        if (url.isNullOrBlank() || redirectUri == null || redirectScheme.isNullOrBlank() ||
            redirectScheme.equals("http", ignoreCase = true) ||
            (redirectScheme.equals("https", ignoreCase = true) && redirectUri.host.isNullOrBlank())
        ) {
            finishWithError("Auth Tab requires an authorize URL and a custom-scheme or HTTPS redirect URI.")
            return
        }

        val browserPackage = CustomTabsClient.getPackageName(this, emptyList())
        if (browserPackage.isNullOrEmpty()) {
            finishWithError(VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB)
            return
        }
        if (!CustomTabsClient.isAuthTabSupported(this, browserPackage)) {
            finishWithError("The selected browser does not support Auth Tab. No Custom Tab fallback was launched.")
            return
        }
        val preferPrivateWebBrowserSession = intent.getBooleanExtra(KEY_INTENT_EXTRA_PRIVATE_BROWSING, false)
        if (preferPrivateWebBrowserSession &&
            !CustomTabsClient.isEphemeralBrowsingSupported(this, browserPackage)
        ) {
            finishWithError("The selected browser does not support ephemeral browsing. No non-private fallback was launched.")
            return
        }

        val authTabIntent = AuthTabIntent.Builder()
            .setEphemeralBrowsingEnabled(preferPrivateWebBrowserSession)
            .build()
        authTabIntent.intent.setPackage(browserPackage)
        AuthenticationDiagnostics.info("Launching Auth Tab: browser=$browserPackage, ephemeral=$preferPrivateWebBrowserSession")
        try {
            if (redirectScheme.equals("https", ignoreCase = true)) {
                authTabIntent.launch(authTabLauncher, url.toUri(), requireNotNull(redirectUri.host), redirectUri.path.orEmpty())
            } else {
                authTabIntent.launch(authTabLauncher, url.toUri(), redirectScheme)
            }
        } catch (exception: ActivityNotFoundException) {
            finishWithError("The selected browser could not launch Auth Tab (${exception.javaClass.simpleName}).")
        } catch (exception: SecurityException) {
            finishWithError("Auth Tab launch was denied (${exception.javaClass.simpleName}).")
        }
    }

    private fun handleAuthTabResult(result: AuthTabIntent.AuthResult) {
        if (isFinishing) return
        AuthenticationDiagnostics.info("Auth Tab result code=${result.resultCode}")
        when (result.resultCode) {
            AuthTabIntent.RESULT_OK -> {
                val redirectUri = intent.getStringExtra(KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI)?.toUri()
                val responseUri = result.resultUri
                if (redirectUri == null) {
                    finishWithError("Auth Tab callback has no configured redirect URI.")
                } else if (responseUri == null) {
                    finishWithError("Auth Tab returned RESULT_OK with no result URI.")
                } else {
                    val schemeMatches = responseUri.scheme == redirectUri.scheme
                    val authorityMatches = responseUri.authority == redirectUri.authority
                    val pathMatches = responseUri.path == redirectUri.path
                    // The portal's Cancel redirect adds "/" to the registered custom-scheme URI.
                    val customSchemeRootPathMatches =
                        !redirectUri.scheme.equals("https", ignoreCase = true) &&
                            !redirectUri.authority.isNullOrEmpty() &&
                            redirectUri.encodedPath.isNullOrEmpty() &&
                            responseUri.encodedPath == "/"
                    AuthenticationDiagnostics.info(
                        "Auth Tab redirect checks: schemeMatches=$schemeMatches, " +
                            "authorityMatches=$authorityMatches, pathMatches=$pathMatches, " +
                            "customSchemeRootPathMatches=$customSchemeRootPathMatches, " +
                            "expectedPathEmpty=${redirectUri.path.isNullOrEmpty()}, " +
                            "responsePathEmpty=${responseUri.path.isNullOrEmpty()}, " +
                            "responsePathRoot=${responseUri.path == "/"}"
                    )
                    val mismatch = when {
                        !schemeMatches -> "scheme"
                        !authorityMatches -> "authority"
                        !pathMatches && !customSchemeRootPathMatches -> "path"
                        else -> null
                    }
                    if (mismatch != null) {
                        finishWithError("Auth Tab returned an unexpected redirect URI: $mismatch mismatch.")
                    } else {
                        AuthenticationDiagnostics.info(
                            "Forwarding validated redirect to SDK: " +
                                "hasCode=${responseUri.isHierarchical && responseUri.getQueryParameter("code") != null}, " +
                                "hasOAuthError=${responseUri.isHierarchical && responseUri.getQueryParameter("error") != null}"
                        )
                        handleRedirectIntent(Intent().setData(responseUri))
                    }
                }
            }
            AuthTabIntent.RESULT_CANCELED -> {
                setResult(RESULT_CODE_CANCELED)
                finish()
            }
            AuthTabIntent.RESULT_VERIFICATION_FAILED ->
                finishWithError("Auth Tab HTTPS redirect verification failed.")
            AuthTabIntent.RESULT_VERIFICATION_TIMED_OUT ->
                finishWithError("Auth Tab HTTPS redirect verification timed out.")
            else -> finishWithError("Auth Tab returned an unexpected result code: ${result.resultCode}.")
        }
    }

    // This override gets called first when the CustomTabs close button or the back button is pressed.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)

        // Auth Tab owns completion via its result callback, not window focus.
        if (isAuthTabFlow) return

        AuthenticationDiagnostics.info(
            "Custom Tab window focus: hasFocus=$hasFocus, lifecycle=${lifecycle.currentState}"
        )

        // We only want to respond to focus changed events when this activity is in "resumed" state.
        // On some devices we get unexpected focus changed events with hasFocus true which cause this Activity
        // to be finished (destroyed) prematurely, for example:
        // - On Oreo log in to portal with OAuth
        // - When the browser window is launched this triggers a focus changed event with hasFocus true but at this point
        //   we do not want to finish this activity -> at this point the activity is in paused state (isResumed == false) so
        //   we can use this to ignore this "rogue" focus changed event.
        if (hasFocus && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            AuthenticationDiagnostics.info("Completing Custom Tab flow on regained window focus")
            if (intent.getStringExtra(KEY_INTENT_EXTRA_PROMPT_TYPE) == VALUE_INTENT_EXTRA_PROMPT_TYPE_SIGN_OUT) {
                // As of now, we don't have a way to get the sign-out response from the browser so we assume if the user
                // returns to this activity by pressing the back button or the "x" button, the sign out was successful.
                val newIntent = Intent().apply {
                    putExtra(KEY_INTENT_EXTRA_IAP_SIGN_OUT_RESPONSE, true)
                }
                setResult(RESULT_CODE_SUCCESS, newIntent)
            } else {
                // if we got here the user must have pressed the back button or the x button while the
                // custom tab was visible
                setResult(RESULT_CODE_CANCELED, Intent())
            }
            finish()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isAuthTabFlow) {
            AuthenticationDiagnostics.warn("Ignoring redirect intent while awaiting the Auth Tab result callback.")
            return
        }
        AuthenticationDiagnostics.info("Custom Tab redirect intent received: uriPresent=${intent.data != null}")
        // if we enter onNewIntent, that means that we have redirected from the custom tab (or an
        // intermediary activity) with the response uri.
        handleRedirectIntent(intent)
    }

    /**
     * Finishes this activity with a response containing a success code and the redirect intent's uri
     * or a canceled code if no uri can be found.
     *
     * @since 200.8.0
     */
    private fun handleRedirectIntent(intent: Intent?) {
        val uri = intent?.data
        AuthenticationDiagnostics.info("Completing browser redirect: uriPresent=${uri != null}")
        if (uri != null) {
            val uriString = uri.toString()
            val newIntent = Intent().apply {
                putExtra(KEY_INTENT_EXTRA_RESPONSE_URI, uriString)
            }
            setResult(RESULT_CODE_SUCCESS, newIntent)
        } else {
            setResult(RESULT_CODE_CANCELED)
        }
        finish()
    }

    /**
     * Finishes this activity with a canceled result code and an error message.
     *
     * @since 300.0.0
     */
    private fun finishWithError(errorMessage: String) {
        AuthenticationDiagnostics.error(errorMessage)
        val newIntent = Intent().apply {
            putExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE, errorMessage)
        }
        setResult(RESULT_CODE_CANCELED, newIntent)
        finish()
    }

    /**
     * An ActivityResultContract that takes a [OAuthUserSignIn] as input and returns an [OAuthUserSignInResult] as output.
     * The output encapsulates the result of an OAuth sign in prompt, which can be a success with a redirect URI,
     * a failure with an exception, or a cancellation.
     *
     * @since 200.8.0
     */
    internal class OAuthUserSignInContract(
        private val useAuthTab: Boolean = false
    ) : ActivityResultContract<OAuthUserSignIn, OAuthUserSignInResult>() {
        override fun createIntent(context: Context, input: OAuthUserSignIn): Intent =
            Intent(context, AuthenticationActivity::class.java).apply {
                putExtra(KEY_INTENT_EXTRA_URL, input.authorizeUrl)
                putExtra(KEY_INTENT_EXTRA_PRIVATE_BROWSING, input.oAuthUserConfiguration.preferPrivateWebBrowserSession)
                if (useAuthTab) {
                    putExtra(KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI, input.oAuthUserConfiguration.redirectUrl)
                }
            }

        override fun parseResult(resultCode: Int, intent: Intent?): OAuthUserSignInResult {
            val redirectUrl = intent?.getStringExtra(KEY_INTENT_EXTRA_RESPONSE_URI)
            val exceptionMessage = intent?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE)
            return when {
                resultCode == RESULT_CODE_SUCCESS && redirectUrl != null -> OAuthUserSignInResult.Success(redirectUrl)
                exceptionMessage == VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB ->
                    OAuthUserSignInResult.Failure(CustomTabsNotFoundException())
                exceptionMessage != null -> OAuthUserSignInResult.Failure(IllegalStateException(exceptionMessage))
                else -> OAuthUserSignInResult.Canceled
            }
        }
    }

    /**
     * An ActivityResultContract that takes a String as input and returns a nullable String as output.
     * The input string represents an IAP authorize URL, and the output string represents a redirect URI as
     * the result of an IAP sign in prompt, or null if the IAP sign in failed. This contract can be used to launch the
     * [AuthenticationActivity] for a result.
     * See [Getting a result from an activity](https://developer.android.com/training/basics/intents/result)
     * for more details.
     *
     * @since 200.8.0
     */
    internal class IapSignInContract : ActivityResultContract<String, IapSignInResult>() {
        override fun createIntent(context: Context, input: String): Intent =
            Intent(context, AuthenticationActivity::class.java).apply {
                putExtra(KEY_INTENT_EXTRA_URL, input)
            }

        override fun parseResult(resultCode: Int, intent: Intent?): IapSignInResult {
            val redirectUri = intent?.getStringExtra(KEY_INTENT_EXTRA_RESPONSE_URI)
            val exceptionMessage = intent?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE)
            return when {
                resultCode == RESULT_CODE_SUCCESS && !redirectUri.isNullOrEmpty() -> IapSignInResult.Success(redirectUri)
                exceptionMessage == VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB ->
                    IapSignInResult.Failure(CustomTabsNotFoundException())
                else -> IapSignInResult.Canceled
            }
        }
    }

    /**
     * An ActivityResultContract that takes a String as input and returns a Boolean as output.
     * The input string represents an IAP sign out URL, and the output boolean indicates whether the
     * IAP sign out was successful or not. This contract can be used to launch the
     * [IapSignOutContract] for a result.
     *
     * @since 200.8.0
     */
    internal class IapSignOutContract : ActivityResultContract<String, IapSignOutResult>() {
        override fun createIntent(context: Context, input: String): Intent =
            Intent(context, AuthenticationActivity::class.java).apply {
                putExtra(KEY_INTENT_EXTRA_URL, input)
                putExtra(KEY_INTENT_EXTRA_PROMPT_TYPE, VALUE_INTENT_EXTRA_PROMPT_TYPE_SIGN_OUT)
            }

        override fun parseResult(resultCode: Int, intent: Intent?): IapSignOutResult {
            val exceptionMessage = intent?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE)
            return when {
                resultCode == RESULT_CODE_SUCCESS -> {
                    val signOutResponse =
                        intent?.getBooleanExtra(KEY_INTENT_EXTRA_IAP_SIGN_OUT_RESPONSE, false) ?: false
                    IapSignOutResult.Success(signOutResponse)
                }
                exceptionMessage == VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB ->
                    IapSignOutResult.Failure(CustomTabsNotFoundException())
                else -> IapSignOutResult.Canceled
            }
        }
    }

    /**
     * Represents the result of an OAuth sign-in operation.
     * @since 300.0.0
     */
    internal sealed class OAuthUserSignInResult {
        data class Success(val redirectUri: String) : OAuthUserSignInResult()
        data class Failure(val exception: Exception) : OAuthUserSignInResult()
        data object Canceled : OAuthUserSignInResult()
    }

    /**
     * Represents the result of an IAP sign-in operation.
     * @since 300.0.0
     */
    internal sealed class IapSignInResult {
        data class Success(val redirectUri: String) : IapSignInResult()
        data class Failure(val exception: Exception) : IapSignInResult()
        data object Canceled : IapSignInResult()
    }

    /**
     * Represents the result of an IAP sign-out operation.
     * @since 300.0.0
     */
    internal sealed class IapSignOutResult {
        data class Success(val result: Boolean) : IapSignOutResult()
        data class Failure(val exception: Exception) : IapSignOutResult()
        data object Canceled : IapSignOutResult()
    }
}

/**
 * Exception thrown when the default browser does not support Custom Tabs.
 *
 * @since 300.0.0
 */
public class CustomTabsNotFoundException internal constructor() :
    Exception(VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB)
