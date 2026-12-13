// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.viewModel

import com.tailscale.ipn.ui.model.Tailcfg
import com.tailscale.ipn.ui.util.resolveDeviceNames

internal enum class DeviceOrder {
  Default,
  Name,
  ReverseName,
  OnlineFirst,
}

internal data class DeviceRows(
    val nodes: List<Tailcfg.Node>,
    val exact: Set<String> = emptySet(),
)

// Home already has the default and online-only lists. Only pay for a search
// or a different ordering when requested. Never mutate the map or pin order.
internal fun HomeDevices.browse(
    query: String,
    onlineOnly: Boolean,
    order: DeviceOrder,
    connected: Boolean,
): DeviceRows {
  val term = query.trim()
  val matches =
      if (connected && term.isNotEmpty()) resolveDeviceNames(groups, term) else emptyList()
  val ids = matches.mapTo(mutableSetOf()) { it.StableID }
  val rows =
      if (term.isEmpty()) {
        if (onlineOnly) online else all
      } else
          buildList {
            for (group in groups) for (node in group.nodes) {
              if (onlineOnly && node.Online != true && node.StableID != selfId) continue
              if (
                  node.StableID in ids ||
                      node.displayName.contains(term, true) ||
                      node.Name.contains(term, true) ||
                      node.Addresses.orEmpty().any { it.contains(term, true) } ||
                      owners[node.User]?.contains(term, true) == true
              )
                  add(node)
            }
          }
  val sorted =
      when (order) {
        DeviceOrder.Default -> rows
        DeviceOrder.Name ->
            rows.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
        DeviceOrder.ReverseName ->
            rows.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.displayName })
        DeviceOrder.OnlineFirst ->
            rows.sortedByDescending { it.Online == true || it.StableID == selfId }
      }
  if (ids.isEmpty()) return DeviceRows(sorted)
  // Name resolution takes precedence, including operators such as host:port.
  // Never duplicate a Smart DNS match as an ordinary substring result.
  val (resolved, rest) = sorted.partition { it.StableID in ids }
  return DeviceRows(resolved + rest, resolved.mapTo(mutableSetOf()) { it.StableID })
}
