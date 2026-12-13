// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.view

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.tailscale.ipn.R
import com.tailscale.ipn.places.*

@Composable
internal fun AddressField(
    address: PlaceAddress?,
    current: Boolean,
    enabled: Boolean,
    onPick: (PlaceAddress?, Boolean) -> Unit,
) {
  val context = LocalContext.current.applicationContext
  val focus = LocalFocusManager.current
  val colors = MaterialTheme.colorScheme
  var input by remember { mutableStateOf("") }
  var retry by remember { mutableIntStateOf(0) }
  val query = input.trim()
  val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
  var result by remember(query, retry) { mutableStateOf<AddressResult?>(null) }
  LaunchedEffect(query, retry, lifecycle) {
    if (lifecycle == Lifecycle.State.RESUMED && query.length >= 3 && result == null)
        result = searchAddresses(query) { geocode(context, it) }
  }
  fun pick(value: PlaceAddress?, here: Boolean = false) {
    focus.clearFocus()
    input = ""
    onPick(value, here)
  }
  if (address != null || current) {
    Surface(shape = RoundedCornerShape(14.dp), color = colors.primaryContainer) {
      Row(
          Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(painterResource(R.drawable.wm_place), null, Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
          Text(
              address?.label ?: stringResource(R.string.places_here),
              style = MaterialTheme.typography.bodyMedium,
          )
          if (address != null)
              Text(
                  stringResource(R.string.places_coordinates, address.lat, address.lon),
                  style = MaterialTheme.typography.bodySmall,
              )
        }
        IconButton(onClick = { pick(null) }, enabled = enabled) {
          Icon(Icons.Outlined.Close, stringResource(R.string.clear_search))
        }
      }
    }
    return
  }
  OutlinedTextField(
      input,
      { input = it.take(220) },
      enabled = enabled,
      modifier = Modifier.fillMaxWidth(),
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      label = { Text(stringResource(R.string.places_address)) },
      leadingIcon = { Icon(Icons.Outlined.Search, null) },
      trailingIcon =
          if (input.isEmpty()) null
          else {
            {
              IconButton(onClick = { input = "" }, enabled = enabled) {
                Icon(Icons.Outlined.Close, stringResource(R.string.clear_search))
              }
            }
          },
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
      keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
  )
  if (query.length < 3) {
    Text(
        stringResource(R.string.places_search_hint),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
    )
    if (query.isEmpty())
        OutlinedButton(
            onClick = { pick(null, true) },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(painterResource(R.drawable.wm_place), null, Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.places_use_here))
        }
  } else {
    when (val state = result) {
      null -> LinearProgressIndicator(Modifier.fillMaxWidth())
      AddressResult.Unavailable -> {
        Text(
            stringResource(R.string.places_search_failed),
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(enabled = enabled, onClick = { retry++ }) {
          Text(stringResource(R.string.try_again))
        }
      }
      is AddressResult.Matches -> {
        if (state.items.isEmpty())
            Text(
                stringResource(R.string.places_no_results),
                style = MaterialTheme.typography.bodyMedium,
            )
        else
            Surface(shape = RoundedCornerShape(14.dp), color = colors.surfaceContainerHigh) {
              Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                state.items.forEachIndexed { index, item ->
                  if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                  Row(
                      Modifier.fillMaxWidth()
                          .clickable(enabled = enabled) { pick(item) }
                          .heightIn(min = 52.dp)
                          .padding(12.dp),
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                        painterResource(R.drawable.wm_place),
                        null,
                        Modifier.size(20.dp),
                        tint = colors.primary,
                    )
                    Text(item.label, style = MaterialTheme.typography.bodyMedium)
                  }
                }
              }
            }
      }
    }
  }
}
