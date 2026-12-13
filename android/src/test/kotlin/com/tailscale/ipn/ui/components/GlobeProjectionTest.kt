// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.components

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class GlobeProjectionTest {
  @Test
  fun clippedRingsMatchEveryVisiblePointInOrderAcrossSeamAndPoles() {
    val rows =
        listOf(
            "-89 011",
            "-60 100110110101",
            "-2 " + "10010".repeat(39),
            "0 " + "0011".repeat(49),
            "39.4 " + "10100".repeat(19),
            "87 011",
        )
    val globe = GlobeProjection(rows)
    val side = 640f
    val center = side * .5f
    val radius = side * .494f
    for (longitude in listOf(-3.31f, -PI.toFloat(), -.1f, 0f, 1.56f, PI.toFloat(), 3.27f)) {
      for (tilt in listOf(-1.35f, -.27f, 0f, .33f, 1.35f)) {
        globe.project(side, longitude, tilt)
        // Brute-force reference with no arc culling or precomputed coordinates.
        val sizes = IntArray(8)
        for (row in rows) {
          val latitude = Math.toRadians(row.substringBefore(' ').toDouble())
          val mask = row.substringAfter(' ')
          val v = sin(latitude).toFloat()
          for (j in mask.indices) {
            val lon = PI * (2.0 * j / mask.length - 1.0)
            val u = (cos(latitude) * sin(lon)).toFloat()
            val w = (cos(latitude) * cos(lon)).toFloat()
            val z = u * sin(longitude) + w * cos(longitude)
            val depth = z * cos(tilt) + v * sin(tilt)
            if (depth < .034f) continue
            val group = (if (mask[j] == '1') 4 else 0) + (depth * 3.999f).toInt()
            val x = u * cos(longitude) - w * sin(longitude)
            val y = z * sin(tilt) - v * cos(tilt)
            val offset = sizes[group]
            assertEquals(center + radius * x, globe.batches[group][offset], .0001f)
            assertEquals(center + radius * y, globe.batches[group][offset + 1], .0001f)
            sizes[group] += 2
          }
        }
        assertArrayEquals(sizes, globe.sizes)
      }
    }
  }

  @Test
  fun projectionCullsRearPointsAndReusesBuffers() {
    val globe = GlobeProjection(listOf("0 0010"))
    val buffers = globe.batches.copyOf()
    globe.project(100f, 0f, 0f)
    assertEquals(2, globe.sizes.sum())
    assertEquals(2, globe.sizes[7])
    assertEquals(50f, globe.batches[7][0], .001f)
    globe.project(100f, Math.PI.toFloat(), 0f)
    assertEquals(2, globe.sizes.sum())
    assertEquals(2, globe.sizes[3])
    buffers.forEachIndexed { index, array -> assertSame(array, globe.batches[index]) }
  }

  @Test
  fun sharedSamplesDoNotShareMutableBuffersAcrossScenes() {
    val samples = GlobeSamples(listOf("0 0010"))
    val first = GlobeProjection(samples)
    val second = GlobeProjection(samples)
    first.project(100f, 0f, 0f)
    second.project(200f, Math.PI.toFloat(), 0f)
    first.project(100f, 0f, 0f)
    assertEquals(2, first.sizes[7])
    assertEquals(2, second.sizes[3])
    assertEquals(50f, first.batches[7][0], .001f)
    assertEquals(100f, second.batches[3][0], .001f)
    first.batches.forEachIndexed { index, array -> assertNotSame(array, second.batches[index]) }
  }

  @Test
  fun viewportAndTiltInvalidateTheCachedProjection() {
    val globe = GlobeProjection(listOf("0 01"))
    globe.project(100f, 0f, 0f)
    globe.project(180f, 0f, 0f)
    assertEquals(90f, globe.batches[7][1], .001f)
    globe.project(180f, 0f, .3f)
    assertTrue(globe.batches[7][1] > 90f)
  }
}
