// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.util

import com.tailscale.ipn.BuildConfig

class AppVersion {
  companion object {
    // Returns the short version of the build version, which is what users typically expect.
    // For instance, if the build version is "1.75.80-t8fdffb8da-g2daeee584df",
    // this function returns "1.75.80".
    private val short = BuildConfig.VERSION_NAME.substringBefore('-')

    fun Short(): String = short
  }
}
