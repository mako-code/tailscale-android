// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.places

import java.io.IOException
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddressSearchTest {
  private val gate = PlaceAddress("Pariser Platz", 52.516, 13.377)

  @Test
  fun filtersInvalidAndDuplicateAddresses() {
    val items =
        listOf(
            gate,
            gate.copy(label = "PARISER PLATZ"),
            gate.copy(label = " "),
            gate.copy(label = "A", lat = 91.0),
            gate.copy(label = "B", lon = Double.NaN),
        )
    assertEquals(listOf(gate), validAddresses(items))
    assertEquals(5, validAddresses(List(12) { gate.copy(label = "Result $it") }).size)
  }

  @Test
  fun coordinateInputNeverCallsProvider() = runTest {
    for (q in listOf("52.516, 13.377", "91,0", "0,181", "ab")) {
      val result = searchAddresses(q) { error("unexpected provider call") } as AddressResult.Matches
      if (q.startsWith("52.")) assertEquals(listOf(gate.copy(label = q)), result.items)
      else assertTrue(result.items.isEmpty())
    }
  }

  @Test
  fun typingCoordinatesDoesNotSendPrefixesToTheGeocoder() = runTest {
    val query = "-33.860, +151.210"
    for (n in 1..query.length) {
      searchAddresses(query.take(n)) { error("unexpected provider call") }
    }
    assertEquals(AddressResult.Matches(listOf(gate)), searchAddresses("10117") { listOf(gate) })
  }

  @Test
  fun cancelledPrefixesDoNotTriggerLookups() = runTest {
    val requests = mutableListOf<String>()
    val lookup: suspend (String) -> List<PlaceAddress> = {
      requests.add(it)
      listOf(gate)
    }
    val prefix = launch { searchAddresses("Par", lookup) }
    advanceTimeBy(300)
    prefix.cancelAndJoin()
    assertEquals(AddressResult.Matches(listOf(gate)), searchAddresses("  Pariser Platz ", lookup))
    assertEquals(listOf("Pariser Platz"), requests)
  }

  @Test
  fun distinguishesNoResultsFromFailure() = runTest {
    assertEquals(AddressResult.Matches(emptyList()), searchAddresses("Berlin") { emptyList() })
    assertEquals(AddressResult.Unavailable, searchAddresses("Berlin") { throw IOException() })
    assertEquals(AddressResult.Unavailable, searchAddresses("Berlin") { awaitCancellation() })
  }
}
