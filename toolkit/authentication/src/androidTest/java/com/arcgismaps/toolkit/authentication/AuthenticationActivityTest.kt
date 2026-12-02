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

import android.app.Instrumentation.ActivityResult
import android.content.Intent
import androidx.browser.auth.AuthTabIntent
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasData
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtra
import androidx.test.espresso.intent.matcher.IntentMatchers.hasExtraWithKey
import androidx.test.espresso.intent.matcher.IntentMatchers.hasPackage
import com.arcgismaps.httpcore.authentication.OAuthUserConfiguration
import com.arcgismaps.httpcore.authentication.OAuthUserSignIn
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.hamcrest.CoreMatchers.allOf
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Instrumentation test to verify [AuthenticationActivity]'s behavior.
 *
 * @since 300.0.0
 */
class AuthenticationActivityTest {

    @Before
    fun setUp() {
        AuthenticationDiagnostics.clear()
        Intents.init()
    }

    @After
    fun tearDown() {
        unmockkAll()
        Intents.release()
        AuthenticationDiagnostics.clear()
    }

    /**
     * Given a device with default browser that does support Custom Tabs,
     * When [AuthenticationActivity] starts due to receiving an intent for OAuth sign-in,
     * Then the activity launches an outgoing intent to launch Custom Tabs. The outgoing
     * intent's action should be `ACTION_VIEW`, contain data with authorize URL as well as extra data
     * with Custom Tabs session package.
     * @since 300.0.0
     */
    @Test
    fun launchesCustomTabsWhenSupported() {
        // Mock the top-level extension so it returns "com.android.chrome" (supports Custom Tabs)
        mockkStatic("com.arcgismaps.toolkit.authentication.ExtensionsKt")
        every { any<android.content.Context>().canDefaultBrowserLaunchCustomTabs() } returns true

        // Define the authorize URL to be used in the intent
        val authorizeUrl = "https://example.com/auth"
        val intent = Intent(ApplicationProvider.getApplicationContext(), AuthenticationActivity::class.java).apply {
            putExtra(KEY_INTENT_EXTRA_URL, authorizeUrl)
        }
        // Launch the AuthenticationActivity with the intent for OAuth sign in
        ActivityScenario.launch<AuthenticationActivity>(intent).use {
            // Verify that an intent to launch Custom Tabs was sent by AuthenticationActivity
            intended(
                allOf(
                    // Verify that the launched intent is a Custom Tabs intent with the expected properties
                    hasAction(Intent.ACTION_VIEW),
                    hasData(authorizeUrl),
                    // Custom Tabs adds android.support.customtabs.extra.SESSION
                    hasExtraWithKey("android.support.customtabs.extra.SESSION")

                )
            )
        }
    }

    /**
     * Given a device with default browser that does not support Custom Tabs
     * When [AuthenticationActivity] starts due to receiving an intent for OAuth sign-in,
     * Then the activity finishes with RESULT_CODE_CANCELED and includes an exception message in the result data
     * @since 300.0.0
     */
    @Test
    fun returnsExceptionWhenNoCustomTabsAvailable() {
        // Mock the top-level extension so it returns null and simulates no browsers that support Custom Tabs
        mockkStatic("com.arcgismaps.toolkit.authentication.ExtensionsKt")
        every { any<android.content.Context>().canDefaultBrowserLaunchCustomTabs() } returns false

        val authorizeUrl = "https://example.com/auth"
        val intent = Intent(ApplicationProvider.getApplicationContext(), AuthenticationActivity::class.java).apply {
            putExtra(KEY_INTENT_EXTRA_URL, authorizeUrl)
        }

        // Launch the AuthenticationActivity with the intent for OAuth sign in
        ActivityScenario.launchActivityForResult<AuthenticationActivity>(intent).use { activityScenario ->
            assertThat(activityScenario.result.resultCode).isEqualTo(RESULT_CODE_CANCELED)
            val exceptionMessage = activityScenario.result.resultData?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE)
            assertThat(exceptionMessage).isEqualTo(VALUE_INTENT_EXTRA_EXCEPTION_MESSAGE_NO_CUSTOM_TAB)
        }
    }

    @Test
    fun oauthContractKeepsBrowserSelectionAndPrivatePreferenceIndependent() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val signIn = mockk<OAuthUserSignIn>()
        every { signIn.authorizeUrl } returns "https://example.com/auth"
        for (privateBrowsing in listOf(false, true)) {
            every { signIn.oAuthUserConfiguration } returns OAuthUserConfiguration(
                "https://example.com",
                "test-client",
                "test-auth://auth",
                preferPrivateWebBrowserSession = privateBrowsing
            )
            for (useAuthTab in listOf(false, true)) {
                val intent = AuthenticationActivity.OAuthUserSignInContract(useAuthTab).createIntent(context, signIn)
                assertThat(intent.getStringExtra(KEY_INTENT_EXTRA_URL)).isEqualTo(signIn.authorizeUrl)
                assertThat(intent.getBooleanExtra(KEY_INTENT_EXTRA_PRIVATE_BROWSING, !privateBrowsing))
                    .isEqualTo(privateBrowsing)
                assertThat(intent.getStringExtra(KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI))
                    .isEqualTo(if (useAuthTab) "test-auth://auth" else null)
            }
        }
    }

    @Test
    fun launchesNonPrivateAuthTabWithoutEphemeralSupport() {
        mockAuthTabSupport(ephemeralSupported = false)
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_CANCELED, null))

        val intent = authTabIntent().putExtra(KEY_INTENT_EXTRA_PRIVATE_BROWSING, false)
        ActivityScenario.launchActivityForResult<AuthenticationActivity>(intent).use { scenario ->
            assertThat(scenario.result.resultCode).isEqualTo(RESULT_CODE_CANCELED)
            intended(
                allOf(
                    hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true),
                    hasExtra(CustomTabsIntent.EXTRA_ENABLE_EPHEMERAL_BROWSING, false)
                )
            )
        }
    }

    @Test
    fun screenDiagnosticsRetainRecentEntriesAndCanBeClearedBetweenAttempts() {
        repeat(205) { AuthenticationDiagnostics.info("event-$it") }
        val messages = AuthenticationDiagnostics.messages.value
        assertThat(messages).hasSize(200)
        assertThat(messages.first()).endsWith(" I event-5")
        assertThat(messages.last()).endsWith(" I event-204")

        AuthenticationDiagnostics.clear()
        AuthenticationDiagnostics.info("next-attempt")
        assertThat(AuthenticationDiagnostics.messages.value).hasSize(1)
        assertThat(AuthenticationDiagnostics.messages.value.single()).endsWith(" I next-attempt")
    }

    @Test
    fun launchesPrivateAuthTabAndCompletesFromResultCallback() {
        mockAuthTabSupport()
        val redirectUrl = "test-auth://auth?code=test-code"
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_OK, Intent().setData(redirectUrl.toUri())))

        ActivityScenario.launchActivityForResult<AuthenticationActivity>(authTabIntent()).use { scenario ->
            val result = scenario.result
            assertThat(AuthenticationActivity.OAuthUserSignInContract().parseResult(result.resultCode, result.resultData))
                .isEqualTo(AuthenticationActivity.OAuthUserSignInResult.Success(redirectUrl))
            intended(
                allOf(
                    hasData("https://example.com/auth"),
                    hasPackage("com.android.chrome"),
                    hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true),
                    hasExtra(AuthTabIntent.EXTRA_REDIRECT_SCHEME, "test-auth"),
                    hasExtra(CustomTabsIntent.EXTRA_ENABLE_EPHEMERAL_BROWSING, true)
                )
            )
            val diagnostics = AuthenticationDiagnostics.messages.value.joinToString("\n")
            assertThat(diagnostics).contains("Launching Auth Tab")
            assertThat(diagnostics).contains("Auth Tab result code=")
            assertThat(diagnostics).doesNotContain("test-code")
            assertThat(diagnostics).doesNotContain("https://example.com/auth")
            assertThat(diagnostics).doesNotContain(redirectUrl)
        }
    }

    @Test
    fun returnsCanceledWhenAuthTabIsClosed() {
        mockAuthTabSupport()
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_CANCELED, null))

        ActivityScenario.launchActivityForResult<AuthenticationActivity>(authTabIntent()).use { scenario ->
            val result = scenario.result
            assertThat(AuthenticationActivity.OAuthUserSignInContract().parseResult(result.resultCode, result.resultData))
                .isEqualTo(AuthenticationActivity.OAuthUserSignInResult.Canceled)
        }
    }

    @Test
    fun rejectsUnexpectedAuthTabRedirect() {
        mockAuthTabSupport()
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_OK, Intent().setData("test-auth://other?code=test-code".toUri())))

        ActivityScenario.launchActivityForResult<AuthenticationActivity>(authTabIntent()).use { scenario ->
            val result = scenario.result
            val parsedResult = AuthenticationActivity.OAuthUserSignInContract()
                .parseResult(result.resultCode, result.resultData)
            assertThat(parsedResult).isInstanceOf(AuthenticationActivity.OAuthUserSignInResult.Failure::class.java)
            assertThat(result.resultData?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE))
                .contains("authority mismatch")
        }
    }

    @Test
    fun rejectsAuthTabSuccessWithoutResultUri() {
        mockAuthTabSupport()
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_OK, Intent()))

        ActivityScenario.launchActivityForResult<AuthenticationActivity>(authTabIntent()).use { scenario ->
            val result = scenario.result
            val parsedResult = AuthenticationActivity.OAuthUserSignInContract()
                .parseResult(result.resultCode, result.resultData)
            assertThat(parsedResult).isInstanceOf(AuthenticationActivity.OAuthUserSignInResult.Failure::class.java)
            assertThat(result.resultData?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE))
                .contains("no result URI")
        }
    }

    @Test
    fun rejectsAuthTabRedirectWithUnexpectedPath() {
        mockAuthTabSupport()
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_OK, Intent().setData("test-auth://auth/other?code=test-code".toUri())))

        ActivityScenario.launchActivityForResult<AuthenticationActivity>(authTabIntent()).use { scenario ->
            val result = scenario.result
            val parsedResult = AuthenticationActivity.OAuthUserSignInContract()
                .parseResult(result.resultCode, result.resultData)
            assertThat(parsedResult).isInstanceOf(AuthenticationActivity.OAuthUserSignInResult.Failure::class.java)
            assertThat(result.resultData?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE))
                .contains("path mismatch")
        }
    }

    @Test
    fun acceptsAddedRootPathOnCustomSchemeCancelRedirectWithoutChangingResponse() {
        mockAuthTabSupport()
        val redirectUrl = "test-auth://auth/?error=access_denied&state=test-state"
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_OK, Intent().setData(redirectUrl.toUri())))

        ActivityScenario.launchActivityForResult<AuthenticationActivity>(authTabIntent()).use { scenario ->
            val result = scenario.result
            assertThat(AuthenticationActivity.OAuthUserSignInContract().parseResult(result.resultCode, result.resultData))
                .isEqualTo(AuthenticationActivity.OAuthUserSignInResult.Success(redirectUrl))
        }
    }

    @Test
    fun rejectsAddedRootPathOnHttpsRedirect() {
        mockAuthTabSupport()
        intending(hasExtra(AuthTabIntent.EXTRA_LAUNCH_AUTH_TAB, true))
            .respondWith(ActivityResult(AuthTabIntent.RESULT_OK, Intent().setData("https://example.com/?code=test-code".toUri())))
        val intent = authTabIntent().putExtra(KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI, "https://example.com")

        ActivityScenario.launchActivityForResult<AuthenticationActivity>(intent).use { scenario ->
            val result = scenario.result
            val parsedResult = AuthenticationActivity.OAuthUserSignInContract()
                .parseResult(result.resultCode, result.resultData)
            assertThat(parsedResult).isInstanceOf(AuthenticationActivity.OAuthUserSignInResult.Failure::class.java)
            assertThat(result.resultData?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE))
                .contains("path mismatch")
        }
    }

    @Test
    fun failsWithoutFallbackWhenAuthTabOrEphemeralBrowsingIsUnsupported() {
        for ((authTabSupported, ephemeralSupported) in listOf(false to true, true to false)) {
            mockAuthTabSupport(authTabSupported, ephemeralSupported)
            ActivityScenario.launchActivityForResult<AuthenticationActivity>(authTabIntent()).use { scenario ->
                val result = scenario.result
                val parsedResult = AuthenticationActivity.OAuthUserSignInContract()
                    .parseResult(result.resultCode, result.resultData)
                assertThat(parsedResult).isInstanceOf(AuthenticationActivity.OAuthUserSignInResult.Failure::class.java)
                assertThat(result.resultData?.getStringExtra(KEY_INTENT_EXTRA_EXCEPTION_MESSAGE))
                    .contains(if (authTabSupported) "ephemeral browsing" else "does not support Auth Tab")
                assertThat(Intents.getIntents().any { it.action == Intent.ACTION_VIEW }).isFalse()
            }
        }
    }

    private fun mockAuthTabSupport(authTabSupported: Boolean = true, ephemeralSupported: Boolean = true) {
        mockkStatic(CustomTabsClient::class)
        every { CustomTabsClient.getPackageName(any(), any<List<String>>()) } returns "com.android.chrome"
        every { CustomTabsClient.isAuthTabSupported(any(), "com.android.chrome") } returns authTabSupported
        every { CustomTabsClient.isEphemeralBrowsingSupported(any(), "com.android.chrome") } returns ephemeralSupported
    }

    private fun authTabIntent(): Intent =
        Intent(ApplicationProvider.getApplicationContext(), AuthenticationActivity::class.java).apply {
            putExtra(KEY_INTENT_EXTRA_URL, "https://example.com/auth")
            putExtra(KEY_INTENT_EXTRA_AUTH_TAB_REDIRECT_URI, "test-auth://auth")
            putExtra(KEY_INTENT_EXTRA_PRIVATE_BROWSING, true)
        }
}
