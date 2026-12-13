// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.dataSource

import com.tailscale.ipn.App
import com.tailscale.ipn.UninitializedApp
import com.tailscale.ipn.ui.localapi.Client
import com.tailscale.ipn.ui.model.Ipn
import com.tailscale.ipn.ui.model.IpnLocal
import com.tailscale.ipn.ui.model.Netmap
import com.tailscale.ipn.ui.notifier.Notifier
import com.tailscale.ipn.util.TSLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

interface UserSwitcherDataSource {
  val state: StateFlow<Ipn.State>
  val netmap: StateFlow<Netmap.NetworkMap?>

  fun loadProfiles(
      scope: CoroutineScope,
      onProfiles: (Result<List<IpnLocal.LoginProfile>>) -> Unit,
      onCurrentProfile: (Result<IpnLocal.LoginProfile>) -> Unit,
  )

  fun logout(scope: CoroutineScope, completionHandler: (Result<String>) -> Unit)

  fun switchProfile(
      scope: CoroutineScope,
      profile: IpnLocal.LoginProfile,
      completionHandler: (Result<String>) -> Unit,
  )

  fun addProfile(scope: CoroutineScope, completionHandler: (Result<String>) -> Unit)

  fun deleteProfile(
      scope: CoroutineScope,
      profile: IpnLocal.LoginProfile,
      completionHandler: (Result<String>) -> Unit,
  )

  fun startVPN()
}

class UserSwitcherDataSourceImpl : UserSwitcherDataSource {
  private val tag = "AndroidUserSwitcherDataSource"

  override val state = Notifier.state
  override val netmap = Notifier.netmap

  override fun loadProfiles(
      scope: CoroutineScope,
      onProfiles: (Result<List<IpnLocal.LoginProfile>>) -> Unit,
      onCurrentProfile: (Result<IpnLocal.LoginProfile>) -> Unit,
  ) {
    val client = Client(scope)
    client.profiles(onProfiles)
    client.currentProfile(onCurrentProfile)
  }

  override fun logout(scope: CoroutineScope, completionHandler: (Result<String>) -> Unit) {
    Client(scope).logout { result ->
      result
          .onSuccess { TSLog.d(tag, "Logout started: $it") }
          .onFailure { TSLog.e(tag, "Error starting logout: ${it.message}") }
      completionHandler(result)
    }
  }

  override fun switchProfile(
      scope: CoroutineScope,
      profile: IpnLocal.LoginProfile,
      completionHandler: (Result<String>) -> Unit,
  ) {
    val reconnect = state.value == Ipn.State.Running || state.value == Ipn.State.Starting
    // Finish the pause/switch pair if the user leaves this screen mid-request.
    // Only the UI callback belongs to the screen.
    val client = Client(App.get().applicationScope)
    client.editPrefs(Ipn.MaskedPrefs().apply { WantRunning = false }) { result ->
      result
          .onSuccess {
            client.switchProfile(profile) { switched ->
              if (reconnect) startVPN()
              scope.launch { completionHandler(switched) }
            }
          }
          .onFailure {
            TSLog.e(tag, "Failed to pause VPN for account change")
            scope.launch { completionHandler(Result.failure(it)) }
          }
    }
  }

  override fun addProfile(scope: CoroutineScope, completionHandler: (Result<String>) -> Unit) {
    Client(scope).addProfile(completionHandler)
  }

  override fun deleteProfile(
      scope: CoroutineScope,
      profile: IpnLocal.LoginProfile,
      completionHandler: (Result<String>) -> Unit,
  ) {
    Client(scope).deleteProfile(profile, completionHandler)
  }

  override fun startVPN() {
    UninitializedApp.get().startVPN()
  }
}
