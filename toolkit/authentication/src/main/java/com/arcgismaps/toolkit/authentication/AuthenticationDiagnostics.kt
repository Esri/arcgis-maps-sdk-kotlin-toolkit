/*
 * Copyright 2026 Esri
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

import android.util.Log
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Branch-local diagnostics. Messages must not contain URLs, credentials, or raw exceptions.
 */
public object AuthenticationDiagnostics {
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val _messages = MutableStateFlow<List<String>>(emptyList())

    /** The latest 200 diagnostic entries, retained until cleared or the process exits. */
    public val messages: StateFlow<List<String>> = _messages.asStateFlow()

    /** Clears the in-memory entries without changing authentication state. */
    public fun clear() {
        _messages.value = emptyList()
    }

    /** Records a sanitized informational event on screen and in Logcat. */
    public fun info(message: String) {
        record(Log.INFO, "I", message)
    }

    /** Records a sanitized warning on screen and in Logcat. */
    public fun warn(message: String) {
        record(Log.WARN, "W", message)
    }

    /** Records a sanitized error on screen and in Logcat. */
    public fun error(message: String) {
        record(Log.ERROR, "E", message)
    }

    private fun record(priority: Int, level: String, message: String) {
        val entry = "${LocalTime.now().format(timeFormat)} $level $message"
        _messages.update { (it + entry).takeLast(200) }
        Log.println(priority, "AuthTabPoC", message)
    }
}
