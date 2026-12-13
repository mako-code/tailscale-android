// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import android.content.Context
import androidx.core.content.edit
import com.tailscale.ipn.mdm.MDMSettings

/** Exported controls are an explicit, device-wide integration. Local controls never opt in. */
internal object ExternalAutomation {
  private const val KEY = "allowExternalApps"

  private fun prefs(context: Context) =
      context.getSharedPreferences("waymesh.automation", Context.MODE_PRIVATE)

  fun setAllowed(context: Context, enabled: Boolean) {
    prefs(context).edit { putBoolean(KEY, enabled) }
  }

  fun permitted(optedIn: Boolean, managed: Boolean) = optedIn && !managed

  @JvmStatic
  fun allowed(context: Context): Boolean =
      permitted(prefs(context).getBoolean(KEY, false), MDMSettings.isMDMConfigured)
}

// Separate non-exported entry points. Never trust a caller-supplied "internal" Intent extra.
class LocalAutomationActivity : AutomationActivity()

class NotificationActionReceiver : IPNReceiver()
