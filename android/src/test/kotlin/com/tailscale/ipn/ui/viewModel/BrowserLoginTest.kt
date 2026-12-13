// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.viewModel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserLoginTest {
  @Test
  fun temporaryServiceEndsOnFailureOrTimeoutButNotBrowserHandoff() = runTest {
    var releases = 0
    val login = BrowserLogin(this, onAbandoned = { releases++ })
    login.start { it(Result.success(Unit)) }
    login.finish()
    advanceUntilIdle()
    assertEquals(0, releases)
    login.start { it(Result.failure(Exception())) }
    advanceUntilIdle()
    assertEquals(1, releases)
    login.start { it(Result.success(Unit)) }
    advanceUntilIdle()
    assertEquals(2, releases)
  }

  @Test
  fun ignoresDuplicateTapsUntilHandoff() = runTest {
    val login = BrowserLogin(this)
    login.start { it(Result.success(Unit)) }
    login.start { error("Repeated tap restarted login") }
    assertEquals(LoginStatus.Waiting, login.state.value)
    login.finish()
    advanceUntilIdle()
    assertEquals(LoginStatus.Idle, login.state.value)
  }

  @Test
  fun timeoutAllowsRetryAndIgnoresOldFailure() = runTest {
    val login = BrowserLogin(this)
    lateinit var original: (Result<Unit>) -> Unit
    login.start { original = it }
    advanceTimeBy(30_000)
    runCurrent()
    assertEquals(LoginStatus.TimedOut, login.state.value)
    login.start { it(Result.success(Unit)) }
    original(Result.failure(Exception()))
    runCurrent()
    assertEquals(LoginStatus.Waiting, login.state.value)
    login.finish()
  }

  @Test
  fun failedRequestAllowsImmediateRetry() = runTest {
    val login = BrowserLogin(this)
    login.start { it(Result.failure(Exception())) }
    advanceUntilIdle()
    assertEquals(LoginStatus.Failed, login.state.value)
    login.start { it(Result.success(Unit)) }
    assertEquals(LoginStatus.Waiting, login.state.value)
    login.finish()
  }
}
