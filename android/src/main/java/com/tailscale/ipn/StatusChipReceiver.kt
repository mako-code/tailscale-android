// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Private notification actions only. Neither gesture changes the VPN.
class StatusChipReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    UninitializedApp.get()
        .hideStatusChip(
            intent.getLongExtra("session", -1L),
            intent.getBooleanExtra("dismissed", true),
        )
  }

  companion object {
    internal fun intent(context: Context, session: Long, dismissed: Boolean): PendingIntent {
      val action =
          Intent(context, StatusChipReceiver::class.java).apply {
            // Distinct identities prevent delayed dismissals from hiding a new session.
            setAction("app.waymesh.android.STATUS.$session.$dismissed")
            putExtra("session", session)
            putExtra("dismissed", dismissed)
          }
      return PendingIntent.getBroadcast(context, 0, action, PendingIntent.FLAG_IMMUTABLE)
    }
  }
}
