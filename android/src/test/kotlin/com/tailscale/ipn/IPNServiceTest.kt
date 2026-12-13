// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IPNServiceTest {
  @Test
  fun delayedStartDoesNotOvertakeStopAndDuplicateRequestsCollapse() = runTest {
    val requested = mutableListOf<Boolean>()
    val callbacks = mutableListOf<(Result<Unit>) -> Unit>()
    val writer =
        RunningPreferenceWriter(backgroundScope) { desired, done ->
          requested.add(desired)
          callbacks.add(done)
        }
    writer.submit(true)
    runCurrent()
    writer.submit(false)
    writer.submit(true)
    writer.submit(false)
    runCurrent()
    assertEquals(listOf(true), requested)
    callbacks.first()(Result.success(Unit))
    runCurrent()
    assertEquals(listOf(true, false), requested)
    callbacks.last()(Result.success(Unit))
    runCurrent()
  }

  @Test
  fun failedOrTimedOutPreferenceEditCannotWedgeFollowingRequests() = runTest {
    val requested = mutableListOf<Boolean>()
    val errors = mutableListOf<Throwable>()
    val writer =
        RunningPreferenceWriter(backgroundScope, { errors.add(it) }) { desired, done ->
          requested.add(desired)
          when (requested.size) {
            1 -> Unit
            2 -> done(Result.failure(Exception()))
            else -> done(Result.success(Unit))
          }
        }
    writer.submit(false)
    runCurrent()
    writer.submit(true)
    advanceTimeBy(35_001)
    writer.submit(false)
    runCurrent()
    assertEquals(listOf(false, true, false), requested)
    assertEquals(2, errors.size)
  }

  @Test
  fun changingRulesCannotWakeAnInactiveTunnel() {
    for (state in com.tailscale.ipn.ui.model.Ipn.State.entries) {
      assertEquals(false, shouldRestartForAppRules(state, false))
      assertEquals(
          state.name == "Running" || state.name == "Starting",
          shouldRestartForAppRules(state, true),
      )
    }
  }

  @Test
  fun allowedPackagesIncludeTailscale() {
    val packages =
        packagesForVpnBuilder(
            packagesList = listOf("com.termux"),
            allowPackages = true,
            tailscalePackageName = "com.tailscale.ipn",
            builtInDisallowedPackages = emptyList(),
        )

    assertEquals(listOf("com.termux", "com.tailscale.ipn"), packages)
  }

  @Test
  fun excludedPackagesIncludeBuiltInDisallowedPackages() {
    val packages =
        packagesForVpnBuilder(
            packagesList = listOf("com.example.excluded"),
            allowPackages = false,
            tailscalePackageName = "com.tailscale.ipn",
            builtInDisallowedPackages = listOf("com.example.builtin"),
        )

    assertEquals(listOf("com.example.excluded", "com.example.builtin"), packages)
  }

  @Test
  fun emptyAllowedPackagesDoesNotAddTailscale() {
    val packages =
        packagesForVpnBuilder(
            packagesList = emptyList(),
            allowPackages = true,
            tailscalePackageName = "com.tailscale.ipn",
            builtInDisallowedPackages = emptyList(),
        )

    assertEquals(emptyList<String>(), packages)
  }

  @Test
  fun allowedPackagesDeduplicatesTailscale() {
    val packages =
        packagesForVpnBuilder(
            packagesList = listOf("com.termux", "com.tailscale.ipn"),
            allowPackages = true,
            tailscalePackageName = "com.tailscale.ipn",
            builtInDisallowedPackages = emptyList(),
        )

    assertEquals(listOf("com.termux", "com.tailscale.ipn"), packages)
  }
}
