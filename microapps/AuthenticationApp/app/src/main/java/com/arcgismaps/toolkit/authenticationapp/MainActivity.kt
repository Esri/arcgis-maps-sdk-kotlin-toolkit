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

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.arcgismaps.ArcGISEnvironment
import com.arcgismaps.toolkit.authentication.AuthenticationDiagnostics
import com.arcgismaps.toolkit.authentication.DialogAuthenticator
import com.esri.microappslib.theme.MicroAppTheme

class MainActivity : ComponentActivity() {
    private val authenticationAppViewModel: AuthenticationAppViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Application context must be set for client certificate authentication.
        ArcGISEnvironment.applicationContext = applicationContext
        setContent {
            MicroAppTheme {
                AuthenticationApp(authenticationAppViewModel)
                DialogAuthenticator(authenticatorState = authenticationAppViewModel.authenticatorState)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticationApp(authenticationAppViewModel: AuthenticationAppViewModel) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Authentication App") }) }
    ) {
        Column(Modifier.padding(it).fillMaxSize()) {
            val infoText = authenticationAppViewModel.infoText.collectAsState().value
            val isLoading = authenticationAppViewModel.isLoading.collectAsState().value
            PortalDetails(
                url = authenticationAppViewModel.url.collectAsState().value,
                onSetUrl = authenticationAppViewModel::setUrl,
                useOAuth = authenticationAppViewModel.useOAuth.collectAsState().value,
                onSetUseOAuth = authenticationAppViewModel::setUseOAuth,
                useAuthTab = authenticationAppViewModel.useAuthTab.collectAsState().value,
                onSetUseAuthTab = authenticationAppViewModel::setUseAuthTab,
                preferPrivateBrowsing = authenticationAppViewModel.preferPrivateBrowsing.collectAsState().value,
                onSetPreferPrivateBrowsing = authenticationAppViewModel::setPreferPrivateBrowsing,
                isLoading = isLoading,
                onSignOut = authenticationAppViewModel::signOut,
                onLoadPortal = authenticationAppViewModel::loadPortal
            )
            InfoScreen(text = infoText, isLoading = isLoading, modifier = Modifier.weight(1f))
            HorizontalDivider()
            DiagnosticLogs(
                messages = AuthenticationDiagnostics.messages.collectAsState().value,
                onClear = AuthenticationDiagnostics::clear,
                modifier = Modifier.weight(2f)
            )
        }
    }
}

@Composable
private fun PortalDetails(
    url: String,
    onSetUrl: (String) -> Unit,
    useOAuth: Boolean,
    onSetUseOAuth: (Boolean) -> Unit,
    useAuthTab: Boolean,
    onSetUseAuthTab: (Boolean) -> Unit,
    preferPrivateBrowsing: Boolean,
    onSetPreferPrivateBrowsing: (Boolean) -> Unit,
    isLoading: Boolean,
    onSignOut: () -> Unit,
    onLoadPortal: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = url,
            enabled = !isLoading,
            onValueChange = onSetUrl,
            label = { Text("Url") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go
            ),
            keyboardActions = KeyboardActions(onAny = { if (!isLoading) onLoadPortal() }),
            singleLine = true
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = useOAuth, onCheckedChange = onSetUseOAuth, enabled = !isLoading)
                Text("Use OAuth", style = MaterialTheme.typography.labelMedium)
            }
            val keyboardController = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current
            Button(
                enabled = !isLoading,
                onClick = {
                    onSignOut()
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
            ) {
                Text(text = "Sign out")
            }
            Button(
                enabled = !isLoading,
                onClick = {
                    onLoadPortal()
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(text = "Load")
            }
        }
        BrowserTestSwitch(
            label = stringResource(R.string.use_auth_tab),
            checked = useAuthTab,
            enabled = useOAuth && !isLoading,
            onCheckedChange = onSetUseAuthTab
        )
        BrowserTestSwitch(
            label = stringResource(R.string.private_browsing),
            checked = preferPrivateBrowsing,
            enabled = useOAuth && !isLoading,
            onCheckedChange = onSetPreferPrivateBrowsing
        )
    }
}

@Composable
private fun BrowserTestSwitch(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun InfoScreen(
    text: String,
    isLoading: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        LazyColumn {
            item {
                Text(text = text)
            }
        }
        if (isLoading) CircularProgressIndicator()
    }
}

@Composable
private fun DiagnosticLogs(
    messages: List<String>,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.diagnostic_logs), style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onClear, enabled = messages.isNotEmpty()) {
                Text(stringResource(R.string.clear_logs))
            }
        }
        SelectionContainer(modifier = Modifier.weight(1f)) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                if (messages.isEmpty()) {
                    item { Text(stringResource(R.string.no_diagnostic_logs)) }
                } else {
                    items(messages) { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
