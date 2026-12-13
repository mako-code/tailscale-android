// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalAutomationTest {
  @Test
  fun requiresConsentOnAnUnmanagedDevice() {
    assertFalse(ExternalAutomation.permitted(false, false))
    assertFalse(ExternalAutomation.permitted(false, true))
    assertFalse(ExternalAutomation.permitted(true, true))
    assertTrue(ExternalAutomation.permitted(true, false))
  }
}
