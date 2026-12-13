// Copyright (c) Tailscale Inc & AUTHORS
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.view

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tailscale.ipn.R
import com.tailscale.ipn.ui.components.ListItemSwitch
import com.tailscale.ipn.ui.components.SettingsPage
import com.tailscale.ipn.ui.model.DnsType
import com.tailscale.ipn.ui.theme.AppTheme
import com.tailscale.ipn.ui.util.AndroidTVUtil
import com.tailscale.ipn.ui.util.ClipboardValueView
import com.tailscale.ipn.ui.util.Lists
import com.tailscale.ipn.ui.util.LoadingIndicator
import com.tailscale.ipn.ui.viewModel.DNSEnablementState
import com.tailscale.ipn.ui.viewModel.DNSSettingsViewModel
import kotlinx.coroutines.launch

data class ViewableRoute(val name: String, val resolvers: List<DnsType.Resolver>)

@Composable
fun DNSSettingsView(
    backToSettings: () -> Unit,
    dnsSettingsViewModel: DNSSettingsViewModel,
    searchDevices: () -> Unit,
) {
  val reportFailure = rememberWriteFailure()
  val actionScope = rememberCoroutineScope()
  val screenState by dnsSettingsViewModel.uiState.collectAsStateWithLifecycle()

  val dnsConfig =
      screenState.dnsConfig.takeUnless {
        screenState.enablementState == DNSEnablementState.PRIVATE || !screenState.useCorpDNS
      }
  val resolvers = dnsConfig?.Resolvers.orEmpty()
  val domains = dnsConfig?.Domains.orEmpty()
  val routes =
      dnsConfig?.Routes.orEmpty().mapNotNull { (name, resolvers) ->
        resolvers?.let { ViewableRoute(name = name, resolvers = it) }
      }

  DNSSettingsScreen(
      state =
          DNSSettingsUIState(
              enablement = screenState.enablementState,
              resolvers = resolvers.map { it.Addr.orEmpty() },
              domains = domains,
              routes = routes,
              mdmHiddenFromUser = screenState.mdmHiddenFromUser,
              useCorpDNS = screenState.useCorpDNS,
          ),
      searchDevices = searchDevices,
      onToggle = { enabled ->
        actionScope.launch {
          if (!LoadingIndicator.tryStart()) return@launch
          try {
            if (dnsSettingsViewModel.setCorpDNS(enabled).isFailure) reportFailure()
          } finally {
            LoadingIndicator.stop()
          }
        }
      },
      backToSettings = backToSettings,
      isTv = AndroidTVUtil.isAndroidTV(),
  )
}

private data class DNSSettingsUIState(
    val enablement: DNSEnablementState,
    val resolvers: List<String>,
    val domains: List<String>,
    val routes: List<ViewableRoute>,
    val mdmHiddenFromUser: Boolean,
    val useCorpDNS: Boolean,
)

@Composable
private fun DNSSettingsScreen(
    state: DNSSettingsUIState,
    onToggle: (Boolean) -> Unit,
    backToSettings: () -> Unit,
    isTv: Boolean,
    searchDevices: () -> Unit = {},
) {
  SettingsPage(R.string.dns_settings, backToSettings, isTv = isTv) {
    LoadingIndicator.Wrap {
      LazyColumn {
        item("state") {
          if (!isTv) com.tailscale.ipn.ui.components.NetworkHero(R.drawable.globe)
          SettingsGroup() {
            ListItem(
                leadingContent = {
                  Icon(
                      painter = painterResource(state.enablement.symbolDrawable),
                      contentDescription = null,
                      tint = state.enablement.tint(),
                      modifier = Modifier.size(36.dp),
                  )
                },
                headlineContent = {
                  Text(
                      stringResource(state.enablement.title),
                      style = MaterialTheme.typography.titleMedium,
                  )
                },
                supportingContent = { Text(stringResource(state.enablement.caption)) },
            )

            if (!state.mdmHiddenFromUser) {
              Lists.ItemDivider()
              ListItemSwitch(
                  if (state.enablement == DNSEnablementState.PRIVATE) R.string.dns_when_private_off
                  else R.string.use_ts_dns,
                  isOn = state.useCorpDNS,
                  onToggle = onToggle,
              )
            }
          }
        }

        if (!isTv)
            item("smart-dns") {
              SectionLabel(R.string.smart_dns)
              SettingsGroup {
                Hint(
                    stringResource(
                        if (state.enablement == DNSEnablementState.NOT_RUNNING)
                            R.string.smart_disconnected
                        else R.string.smart_detail
                    )
                )
                if (state.enablement != DNSEnablementState.NOT_RUNNING)
                    WaymeshLink(R.drawable.wm_server, R.string.smart_lookup, searchDevices)
              }
            }
        if (state.resolvers.isNotEmpty()) {
          item("resolversHeader") { Lists.SectionDivider(stringResource(R.string.resolvers)) }

          items(state.resolvers) { resolver ->
            SettingsGroup(spaced = true) { ClipboardValueView(resolver) }
          }
        }

        if (state.domains.isNotEmpty()) {
          item("domainsHeader") { Lists.SectionDivider(stringResource(R.string.search_domains)) }

          items(state.domains) { domain ->
            SettingsGroup(spaced = true) { ClipboardValueView(domain) }
          }
        }

        if (state.routes.isNotEmpty()) {
          state.routes.forEach { route ->
            item { Lists.SectionDivider("Route: ${route.name}") }

            items(route.resolvers) { resolver ->
              SettingsGroup(spaced = true) { ClipboardValueView(resolver.Addr.orEmpty()) }
            }
          }
        }
      }
    }
  }
}

@Preview(showSystemUi = true)
@Composable
fun DNSSettingsPreview() {
  AppTheme {
    DNSSettingsScreen(
        state =
            DNSSettingsUIState(
                enablement = DNSEnablementState.ENABLED,
                resolvers = listOf("1.1.1.1"),
                domains = listOf("tailscale.com"),
                routes = listOf(ViewableRoute(name = "Route", resolvers = emptyList())),
                mdmHiddenFromUser = false,
                useCorpDNS = true,
            ),
        onToggle = {},
        backToSettings = {},
        isTv = false,
    )
  }
}
