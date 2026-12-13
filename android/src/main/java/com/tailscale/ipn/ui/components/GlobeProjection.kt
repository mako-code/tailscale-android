// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.components

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

private const val Horizon = .034f
private const val FullCircle = (2 * PI).toFloat()

// Depth around a ring is vertical + horizontal * cos(delta longitude).
// Preserve the original order by splitting an arc crossing the seam.
private inline fun GlobeSamples.Ring.visibleArcs(
    meridian: Float,
    vertical: Float,
    horizontal: Float,
    project: (Int, Int) -> Unit,
) {
  val end = start + count
  if (horizontal <= 0f) return project(start, end)
  val cutoff = (Horizon - .000002f - vertical) / horizontal
  if (cutoff >= 1f) return
  if (cutoff <= -1f) return project(start, end)
  val middle = meridian * count
  val span = GlobeSamples.visibleSpan(cutoff) * count
  val left = ceil(middle - span).toInt()
  val right = (middle + span).toInt() + 1
  when {
    right - left >= count -> project(start, end)
    left < 0 -> {
      project(start, start + right)
      project(end + left, end)
    }
    right > count -> {
      project(start, start + right - count)
      project(start + left, end)
    }
    else -> project(start + left, start + right)
  }
}

// Points on each latitude share the same height and radius. Store those once
// and retain longitude order, so we can skip entire arcs on the far side.
internal class GlobeSamples(rows: List<String>) {
  internal class Ring(val start: Int, val count: Int, val height: Float, val radius: Float)

  companion object {
    // Precompute half-widths in turns alongside the mask. Round the cutoff down so we only
    // overestimate the arc. Projection still uses the exact depth test at its edges.
    private const val Steps = 512
    private val spans = FloatArray(2 * Steps + 1) { acos(it.toFloat() / Steps - 1f) / FullCircle }

    fun visibleSpan(cutoff: Float) = spans[((cutoff + 1f) * Steps).toInt()]
  }

  val count = rows.sumOf { it.length - it.indexOf(' ') - 1 }
  val xz = FloatArray(count * 2)
  val baseGroup = ByteArray(count)
  val rings: Array<Ring>
  val landCount: Int

  init {
    var i = 0
    var totalLand = 0
    rings =
        Array(rows.size) { index ->
          val row = rows[index]
          val lat = Math.toRadians(row.substringBefore(' ').toDouble())
          val samples = row.substringAfter(' ')
          val radius = cos(lat)
          val ring = Ring(i, samples.length, sin(lat).toFloat(), radius.toFloat())
          for (j in samples.indices) {
            val lon = Math.PI * (2.0 * j / samples.length - 1.0)
            xz[2 * i] = (radius * sin(lon)).toFloat()
            xz[2 * i + 1] = (radius * cos(lon)).toFloat()
            if (samples[j] == '1') {
              baseGroup[i] = 4
              totalLand++
            }
            i++
          }
          ring
        }
    landCount = totalLand
  }
}

internal class GlobeProjection(private val samples: GlobeSamples) {
  constructor(rows: List<String>) : this(GlobeSamples(rows))

  val sizes = IntArray(8)
  val batches =
      Array(8) {
        FloatArray(2 * if (it < 4) samples.count - samples.landCount else samples.landCount)
      }
  private var lastSide = Float.NaN
  private var lastLongitude = Float.NaN
  private var lastTilt = Float.NaN

  fun project(side: Float, longitude: Float, tilt: Float) {
    // Layer invalidations and theme changes can redraw an otherwise static Earth.
    if (side == lastSide && longitude == lastLongitude && tilt == lastTilt) return
    lastSide = side
    lastLongitude = longitude
    lastTilt = tilt
    val a = cos(longitude)
    val b = sin(longitude)
    val c = cos(tilt)
    val d = sin(tilt)
    val r = side * .494f
    val center = side * .5f
    val meridian = ((longitude / (2 * PI) % 1.0 + 1.5) % 1.0).toFloat()
    val xz = samples.xz
    val baseGroup = samples.baseGroup
    sizes.fill(0)
    for (ring in samples.rings) {
      val vertical = ring.height * d
      val horizontal = ring.radius * c
      val yOffset = ring.height * c
      ring.visibleArcs(meridian, vertical, horizontal) { start, end ->
        for (i in start until end) {
          val u = xz[i * 2]
          val w = xz[i * 2 + 1]
          val z = u * b + w * a
          val depth = z * c + vertical
          if (depth < Horizon) continue
          val x = u * a - w * b
          val y = z * d - yOffset
          val group = baseGroup[i] + (depth * 3.999f).toInt()
          val points = batches[group]
          val offset = sizes[group]
          points[offset] = center + r * x
          points[offset + 1] = center + r * y
          sizes[group] = offset + 2
        }
      }
    }
  }
}
