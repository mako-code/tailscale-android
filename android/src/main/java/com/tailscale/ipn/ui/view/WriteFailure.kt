// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause
package com.tailscale.ipn.ui.view

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.tailscale.ipn.R

@Composable
internal fun rememberWriteFailure(): () -> Unit {
  val context = LocalContext.current.applicationContext
  return { Toast.makeText(context, R.string.wm_write_error, Toast.LENGTH_LONG).show() }
}
