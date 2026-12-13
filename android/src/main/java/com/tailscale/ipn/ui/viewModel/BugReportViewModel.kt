// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.viewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tailscale.ipn.ui.localapi.Client
import com.tailscale.ipn.ui.util.set
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class BugReportViewModel : ViewModel() {
  val bugReportID: StateFlow<String> = MutableStateFlow("")

  val failed = MutableStateFlow(false)

  val loading = MutableStateFlow(false)

  fun retry() {
    if (!loading.compareAndSet(false, true)) return
    failed.value = false
    Client(viewModelScope).bugReportId { result ->
      loading.value = false
      result
          .onSuccess { if (it.isBlank()) failed.value = true else bugReportID.set(it.trim()) }
          .onFailure { failed.value = true }
    }
  }
}
