// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.components

import androidx.compose.runtime.saveable.SaverScope
import kotlin.math.PI
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class GlobeRotationTest {
  @Test
  fun stationaryResetNeedsNoAnimationFrameClock() = runTest {
    val rotation = GlobeRotation()
    rotation.turn(0f, 0f)
    rotation.reset(true)
    assertFalse(rotation.manual)
    assertEquals(0f, rotation.longitude, 0f)
    assertEquals(GlobeRotation().tilt, rotation.tilt, 0f)
  }

  @Test
  fun largeDragWrapsLongitudeAndPreservesTilt() {
    val rotation = GlobeRotation()
    val tilt = rotation.tilt
    rotation.turn((6 * PI + .4).toFloat(), -.2f)
    assertEquals(-.4f, rotation.longitude, .0001f)
    assertEquals(tilt - .2f, rotation.tilt, .0001f)
  }

  @Test
  fun projectedDotsFollowTheFinger() {
    val globe = GlobeProjection(listOf("0 01")) // sample on the central meridian
    val rotation = GlobeRotation()
    fun point(): Pair<Float, Float> {
      globe.project(100f, rotation.longitude, rotation.tilt)
      val batch = globe.batches[globe.sizes.indexOfFirst { it > 0 }]
      return batch[0] to batch[1]
    }
    val start = point()
    rotation.turn(.3f, .16f)
    val end = point()
    assertTrue(end.first > start.first)
    assertTrue(end.second > start.second)
  }

  @Test
  fun turnTakesOverWithoutSnappingBack() {
    val rotation = GlobeRotation()
    rotation.ambient(.35f)
    rotation.turn(.1f, 0f)
    rotation.ambient(0f)
    assertEquals(.25f, rotation.longitude, .0001f)
    rotation.turn((2 * PI).toFloat(), 0f)
    assertEquals(.25f, rotation.longitude, .0001f)
  }

  @Test
  fun tiltStopsBeforePolesAndReversesImmediately() {
    val rotation = GlobeRotation()
    rotation.turn(0f, 10f)
    val limit = rotation.tilt
    assertTrue(limit in 1f..1.57f)
    rotation.turn(0f, -.2f)
    assertEquals(limit - .2f, rotation.tilt, .0001f)
    rotation.turn(0f, -10f)
    assertEquals(-limit, rotation.tilt, .0001f)
  }

  @Test
  fun savesOnlyUserOrientationAndCanResetWithoutAnimation() = runTest {
    val rotation = GlobeRotation()
    val scope = SaverScope { true }
    val saver = GlobeRotation.Saver
    assertNull(with(saver) { scope.save(rotation) })
    rotation.turn(1.7f, -.4f)
    val restored = saver.restore(with(saver) { scope.save(rotation) }!!)!!
    assertTrue(restored.manual)
    assertEquals(rotation.longitude, restored.longitude, .0001f)
    assertEquals(rotation.tilt, restored.tilt, .0001f)
    restored.reset(false)
    assertFalse(restored.manual)
    assertEquals(0f, restored.longitude, 0f)
    assertEquals(GlobeRotation().tilt, restored.tilt, 0f)
  }
}
