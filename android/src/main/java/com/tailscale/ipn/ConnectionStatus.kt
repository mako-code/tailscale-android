// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import com.tailscale.ipn.ui.model.Ipn

// Track the underlying session even while the user has the timer disabled.
// Pref changes and updates to exit-node names must not reset elapsed time.
internal fun connectionStart(previous: Long?, state: Ipn.State, active: Boolean, now: Long): Long? =
    if (active && state == Ipn.State.Running) previous ?: now else null

internal enum class StatusOption(val preference: String) {
  Timer("liveStatus"),
  Chip("statusChip"),
}

// The timer and the chip are separate choices. An existing timer preference
// must never silently opt a user into a promoted notification.
internal data class ConnectionDisplay(val timer: Boolean = false, val chip: Boolean = false) {
  fun withOption(option: StatusOption, enabled: Boolean) =
      when (option) {
        StatusOption.Chip -> copy(chip = enabled)
        StatusOption.Timer -> copy(timer = enabled)
      }

  fun forSession(
      since: Long?,
      supportsChip: Boolean,
      dismissedSession: Long? = null,
  ): ConnectionDisplay =
      if (since == null || since == dismissedSession) ConnectionDisplay()
      else copy(chip = chip && supportsChip)
}
