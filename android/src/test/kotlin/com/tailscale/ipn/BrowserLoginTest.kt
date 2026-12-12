// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserLoginTest {
  @Test
  fun defersUntilResumeWithoutReopeningOnReturn() = runTest {
    val dispatcher = UnconfinedTestDispatcher(testScheduler)
    Dispatchers.setMain(dispatcher)
    try {
      val owner =
          object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
          }
      val lifecycle = owner.lifecycle
      val pending = MutableStateFlow<String?>(null)
      val opened = mutableListOf<String>()
      val url = "https://example.com/login"
      launch(dispatcher) { lifecycle.collectBrowserLogins(pending) { opened.add(it) } }

      lifecycle.currentState = Lifecycle.State.RESUMED
      lifecycle.currentState = Lifecycle.State.CREATED
      pending.value = url
      assertEquals(emptyList<String>(), opened)

      lifecycle.currentState = Lifecycle.State.RESUMED
      assertEquals(listOf(url), opened)
      lifecycle.currentState = Lifecycle.State.STARTED
      lifecycle.currentState = Lifecycle.State.RESUMED
      assertEquals(listOf(url), opened)

      // An explicit retry can deliver the same URL again.
      pending.value = url
      assertEquals(listOf(url, url), opened)
      lifecycle.currentState = Lifecycle.State.DESTROYED
    } finally {
      Dispatchers.resetMain()
    }
  }
}
