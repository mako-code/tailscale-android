// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn

import com.tailscale.ipn.mdm.MDMSettings
import com.tailscale.ipn.ui.localapi.Client
import com.tailscale.ipn.ui.model.Ipn
import com.tailscale.ipn.ui.notifier.Notifier
import com.tailscale.ipn.ui.util.AdvertisedRoutesHelper
import com.tailscale.ipn.ui.util.LoadingIndicator
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal fun routeAllowed(p: RoutePreset, available: Set<String>) =
    (p.exit.isEmpty() || p.exit in available) &&
        (!p.include || p.packages.isNotEmpty()) &&
        p.packages.none { it.isBlank() }

internal fun RoutePreset.matches(p: Ipn.Prefs) =
    exit == p.activeExitNodeID.orEmpty() && dns == p.CorpDNS

internal fun currentRoute(name: String, prefs: Ipn.Prefs): RoutePreset {
  val app = App.get()
  return RoutePreset(
      name,
      prefs.activeExitNodeID.orEmpty(),
      prefs.CorpDNS,
      app.allowSelectedPackages(),
      app.selectedPackageNames().toSet() - app.builtInDisallowedPackageNames.toSet(),
  )
}

internal object RoutingProfiles {

  val busy = MutableStateFlow(false)
  val result = MutableStateFlow<Int?>(null)

  fun apply(owner: String, profile: RoutePreset? = null, exit: String = "") {
    if (!LoadingIndicator.tryStart()) return
    busy.value = true
    result.value = null
    App.get().applicationScope.launch {
      try {
        result.value =
            withTimeoutOrNull(20000) { applyChecked(owner, profile, exit) } ?: R.string.tools_review
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        result.value = R.string.tools_route_failed
      } finally {
        busy.value = false
        LoadingIndicator.stop()
      }
      val shown = result.value ?: return@launch
      delay(5000)
      result.compareAndSet(shown, null)
    }
  }

  private suspend fun applyChecked(owner: String, profile: RoutePreset?, exit: String): Int =
      coroutineScope {
        val app = App.get()
        val client = Client(this)
        val fail = R.string.tools_route_failed
        fun ready() =
            !MDMSettings.isMDMConfigured &&
                Notifier.state.value == Ipn.State.Running &&
                app.hasActiveVpn()
        if (!ready() || activeAccount() != owner) return@coroutineScope fail
        val prefs = awaitSingleCallback(client::prefs).getOrNull() ?: return@coroutineScope fail
        val old = currentRoute("", prefs)
        val next = profile ?: old.copy(exit = exit)
        val available =
            Notifier.netmap.value
                ?.Peers
                .orEmpty()
                .filter { it.isExitNode && it.Online == true }
                .map { it.StableID }
                .toSet()
        if (
            !routeAllowed(next, available) ||
                next.packages.any { it in app.builtInDisallowedPackageNames } ||
                AdvertisedRoutesHelper.exitNodeOnFromPrefs(prefs) ||
                !ready() ||
                activeAccount() != owner
        )
            return@coroutineScope fail
        if (
            next.include &&
                next.packages.none {
                  runCatching { app.packageManager.getApplicationInfo(it, 0) }.isSuccess
                }
        )
            return@coroutineScope fail
        suspend fun write(p: RoutePreset): Boolean {
          val mask =
              Ipn.MaskedPrefs().apply {
                ExitNodeID = p.exit
                if (profile != null) CorpDNS = p.dns
              }
          return awaitSingleCallback<Ipn.Prefs> { client.editPrefs(mask, it) }
              .getOrNull()
              ?.let { p.matches(it) } == true
        }
        if (!next.matches(prefs) && !write(next)) {
          // Re-read after an ambiguous response. Never restore over a different account.
          if (ready() && activeAccount() == owner) {
            val observed = awaitSingleCallback(client::prefs).getOrNull()
            if (observed == null) return@coroutineScope R.string.tools_review
            if (!old.matches(observed) && (!next.matches(observed) || !write(old)))
                return@coroutineScope R.string.tools_review
          }
          return@coroutineScope fail
        }
        if (!ready() || activeAccount() != owner) return@coroutineScope R.string.tools_review
        if (profile != null && (old.packages != next.packages || old.include != next.include)) {
          val saved = runCatching {
            app.saveProfilePackages(next.packages, next.include)
          }
              .getOrDefault(false)
          if (!saved) {
            val restored = app.saveProfilePackages(old.packages, old.include)
            return@coroutineScope if (restored && activeAccount() == owner && write(old)) fail
            else R.string.tools_review
          }
          app.restartVPN()
        }
        Everyday.log(Event.ROUTE)
        R.string.tools_applied
      }
}
