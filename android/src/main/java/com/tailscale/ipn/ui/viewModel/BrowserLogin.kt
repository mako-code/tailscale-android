// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.viewModel

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class LoginStatus {
  Idle,
  Waiting,
  Failed,
  TimedOut,
}

// Owned by the main screen's ViewModel so rotation can't restart the control client.
internal class BrowserLogin(private val scope: CoroutineScope) {
  private val status = MutableStateFlow(LoginStatus.Idle)
  val state = status.asStateFlow()
  private var timeout: Job? = null

  fun start(request: ((Result<Unit>) -> Unit) -> Unit) {
    if (timeout != null) return
    status.value = LoginStatus.Waiting
    val attempt = scope.launch {
      delay(30_000)
      finish(LoginStatus.TimedOut)
    }
    timeout = attempt
    // A successful API call only starts authentication. Wait for the browser handoff.
    request { result ->
      result.onFailure { scope.launch { if (timeout === attempt) finish(LoginStatus.Failed) } }
    }
  }

  fun finish(result: LoginStatus = LoginStatus.Idle) {
    timeout?.cancel()
    timeout = null
    status.value = result
  }
}
