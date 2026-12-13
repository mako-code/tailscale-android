// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.viewModel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class LoginStatus {
  Idle,
  Waiting,
  Delayed,
  Offline,
  ControlDns,
  LoginDns,
  Failed,
  TimedOut,
}

// All state transitions run on the ViewModel's main dispatcher. The network engine
// can accept a request long before it has a link, or never obtain one at all.
internal class BrowserLogin(
    private val scope: CoroutineScope,
    private val diagnose: suspend () -> LoginStatus? = { null },
    private val onAbandoned: () -> Unit = {},
    private val recover: suspend CoroutineScope.() -> Unit = {},
) {
  private val status = MutableStateFlow(LoginStatus.Idle)
  val state = status.asStateFlow()
  private var active: Job? = null

  fun start(request: CoroutineScope.((Result<Unit>) -> Unit) -> Unit) {
    if (status.value == LoginStatus.Waiting) return
    active?.cancel()
    val attempt = Job(scope.coroutineContext[Job])
    active = attempt
    val work = CoroutineScope(scope.coroutineContext + attempt)
    status.value = LoginStatus.Waiting
    work.launch {
      delay(5_000)
      if (status.value == LoginStatus.Waiting) status.value = LoginStatus.Delayed
      delay(25_000)
      // Preserve specific diagnostics after the retry window ends.
      finish(if (status.value == LoginStatus.Delayed) LoginStatus.TimedOut else status.value)
    }
    work.launch {
      delay(1_500)
      val issue = optionalLoginCheck { diagnose() }
      if (issue != null && active === attempt) status.value = issue
    }
    try {
      work.request { result ->
        work.launch {
          if (result.isFailure) {
            if (status.value == LoginStatus.Waiting || status.value == LoginStatus.Delayed)
                finish(LoginStatus.Failed)
            else finish(status.value)
          } else {
            // A normal handoff cancels this job before the first status read.
            delay(1_200)
            optionalLoginCheck { recover() }
          }
        }
      }
    } catch (cancelled: CancellationException) {
      finish()
      throw cancelled
    } catch (_: Exception) {
      finish(LoginStatus.Failed)
    }
  }

  // An unavailable DNS or status service must never cancel the login attempt
  // or its deadline. Cancellation of the attempt itself still propagates.
  private suspend fun <T> optionalLoginCheck(check: suspend () -> T): T? =
      try {
        check()
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: Exception) {
        null
      }

  fun finish(result: LoginStatus = LoginStatus.Idle) {
    active?.cancel()
    active = null
    status.value = result
    if (result != LoginStatus.Idle) onAbandoned()
  }
}
