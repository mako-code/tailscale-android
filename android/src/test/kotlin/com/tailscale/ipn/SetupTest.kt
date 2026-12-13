// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import com.tailscale.ipn.ui.model.Ipn.State
import com.tailscale.ipn.ui.view.SetupStep
import com.tailscale.ipn.ui.view.setupStep
import com.tailscale.ipn.ui.viewModel.validControlServer
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class SetupTest {
  @Test
  fun foregroundStatusEndsOnLogoutOrStopOnlyAfterTheSessionStarts() = runTest {
    for (end in listOf(State.NeedsLogin, State.InUseOtherUser, State.Stopped)) {
      val states = mutableListOf<State>()
      flowOf(
              State.Stopped,
              State.NeedsLogin,
              State.Starting,
              State.Running,
              State.Starting,
              State.NeedsMachineAuth,
              State.Running,
              end,
              State.Running,
          )
          .onEach { states.add(it) }
          .awaitSessionEnd()
      assertEquals(8, states.size)
      assertEquals(end, states.last())
    }
  }

  @Test
  fun timerAndChipAreIndependentAndOffByDefault() {
    val off = ConnectionDisplay()
    assertFalse(off.timer || off.chip)
    val existing = off.withOption(StatusOption.Timer, true)
    assertTrue(existing.timer)
    assertFalse(existing.chip)
    val both = existing.withOption(StatusOption.Chip, true)
    assertEquals(existing, both.withOption(StatusOption.Chip, false))
    assertEquals(ConnectionDisplay(chip = true), both.withOption(StatusOption.Timer, false))
    assertEquals("liveStatus", StatusOption.Timer.preference)
    assertNotEquals(StatusOption.Timer.preference, StatusOption.Chip.preference)
  }

  @Test
  fun onlyPromoteAnActiveSupportedSessionAndRespectDismissal() {
    val both = ConnectionDisplay(timer = true, chip = true)
    assertEquals(ConnectionDisplay(), both.forSession(null, true))
    assertEquals(ConnectionDisplay(timer = true), both.forSession(100, false))
    assertEquals(both, both.forSession(100, true))
    assertEquals(ConnectionDisplay(), both.forSession(100, true, dismissedSession = 100))
    assertEquals(both, both.forSession(200, true, dismissedSession = 100))
  }

  @Test
  fun alternateServerHasAnExplicitHostAndValidPort() {
    listOf("https://control.example.com", "http://127.0.0.1:50562", "https://[::1]:443/base/")
        .forEach { assertTrue(it, validControlServer(it)) }
    listOf(
            "httpx://typo",
            "https:///empty",
            "https://host:99999",
            "https://user@host",
            "https://host:",
            "https://host?key=value",
        )
        .forEach { assertFalse(it, validControlServer(it)) }
  }

  @Test
  fun consentAndSignInAreDistinct() {
    assertEquals(SetupStep.Welcome, setupStep(false, false, State.NeedsLogin, false, false))
    assertEquals(SetupStep.Permission, setupStep(true, false, State.NeedsLogin, false, false))
    assertEquals(SetupStep.SignIn, setupStep(true, true, State.NeedsLogin, false, false))
    assertEquals(SetupStep.Permission, setupStep(true, false, State.Running, false, true))
  }

  @Test
  fun onlyAnApprovedLiveTunnelCompletesSetup() {
    for (state in State.entries) {
      for (active in listOf(false, true)) {
        assertEquals(
            active && state == State.Running,
            setupStep(true, true, state, active, true) == SetupStep.Ready,
        )
      }
    }
    assertEquals(SetupStep.Approval, setupStep(true, true, State.NeedsMachineAuth, true, true))
    assertEquals(SetupStep.Connecting, setupStep(true, true, State.Running, false, true))
    assertEquals(SetupStep.Ready, setupStep(false, true, State.Running, true, true))
  }

  @Test
  fun manualStopDoesNotLookLikeAFirstLogin() {
    assertEquals(SetupStep.Paused, setupStep(true, true, State.Stopped, false, true))
    assertEquals(SetupStep.SignIn, setupStep(true, true, State.Stopped, false, false))
  }

  @Test
  fun elapsedTimeBelongsToTheTunnel() {
    assertNull(connectionStart(null, State.Starting, true, 20))
    assertNull(connectionStart(null, State.Running, false, 30))
    val since = connectionStart(null, State.Running, true, 100)
    assertEquals(100L, since)
    assertEquals(since, connectionStart(since, State.Running, true, 900))
    assertNull(connectionStart(since, State.NeedsMachineAuth, true, 1000))
    assertNull(connectionStart(since, State.Stopped, true, 1000))
    assertNull(connectionStart(since, State.Running, false, 1000))
    assertEquals(1020L, connectionStart(null, State.Running, true, 1020))
  }
}
