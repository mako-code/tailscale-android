// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.util.packFloats
import androidx.compose.ui.util.unpackFloat1
import androidx.compose.ui.util.unpackFloat2
import kotlin.math.PI
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal const val GlobeDiameterFraction = .882f
private const val FullTurn = (2 * PI).toFloat()
private const val MaxTilt = 1.35f
private const val RestTilt = .33161f

// The visible hemisphere has a radius of half the diameter. Near its centre
// one radian moves a point by one radius. Longitude runs opposite screen X.
@Stable
internal class GlobeRotation(initial: Float = 0f) {
  // Both axes change together during drags and animation. Publish one
  // draw-state change per sample without allocating a pair of boxed floats.
  private var pose by mutableLongStateOf(packFloats(initial, RestTilt + initial * .13f))
  val longitude: Float
    get() = unpackFloat1(pose)

  val tilt: Float
    get() = unpackFloat2(pose)

  var manual by mutableStateOf(false)
    private set

  fun turn(horizontal: Float, vertical: Float) {
    if (!manual) manual = true
    val current = pose
    var angle = unpackFloat1(current) - horizontal
    if (abs(angle) >= FullTurn) angle %= FullTurn
    val nextLongitude =
        when {
          angle > PI -> angle - FullTurn
          angle < -PI -> angle + FullTurn
          else -> angle
        }
    pose = packFloats(nextLongitude, (unpackFloat2(current) + vertical).coerceIn(-MaxTilt, MaxTilt))
  }

  fun ambient(angle: Float) {
    if (manual) return
    pose = packFloats(angle, RestTilt + angle * .13f)
  }

  suspend fun glide(x: Float, y: Float) {
    // Limit fast flicks and settle after a single short deceleration.
    val dx = x.coerceIn(-7f, 7f)
    val dy = y.coerceIn(-4f, 4f)
    if (abs(dx) + abs(dy) < .15f) return
    var last = 0f
    animate(0f, 1f, animationSpec = tween(660, easing = LinearEasing)) { progress, _ ->
      val remaining = 1 - progress
      val distance = .22f * (1 - remaining * remaining * remaining)
      turn(dx * (distance - last), dy * (distance - last))
      last = distance
    }
  }

  suspend fun reset(motion: Boolean) {
    val x = longitude
    val y = tilt
    manual = true
    if (motion && (x != 0f || y != RestTilt))
        animate(0f, 1f, animationSpec = tween(440, easing = WaymeshEase)) { t, _ ->
          pose = packFloats(x * (1 - t), y + (RestTilt - y) * t)
        }
    pose = packFloats(0f, RestTilt)
    manual = false
  }

  companion object {
    val Saver =
        listSaver<GlobeRotation, Float>(
            save = { if (it.manual) listOf(it.longitude, it.tilt) else emptyList() },
            restore = { values ->
              GlobeRotation().apply {
                if (values.isNotEmpty()) turn(-values[0], values[1] - RestTilt)
              }
            },
        )
  }
}

@Composable
internal fun rememberGlobeRotation(
    motion: Boolean,
    globeTaps: Int,
    seeking: Boolean,
): GlobeRotation {
  val played = rememberSaveable(globeTaps, seeking) { mutableStateOf(false) }
  val rotation =
      rememberSaveable(saver = GlobeRotation.Saver) {
        GlobeRotation(if (motion && !played.value) -.48f else 0f)
      }
  LaunchedEffect(rotation.manual, motion, globeTaps, seeking) {
    if (rotation.manual) played.value = true
    if (!motion || played.value) return@LaunchedEffect
    played.value = true
    val swing = if (seeking) -.26f else if (globeTaps == 0) .20f else .14f
    animate(rotation.longitude, swing, animationSpec = tween(if (seeking) 1100 else 2550)) { t, _ ->
      rotation.ambient(t)
    }
    animate(swing, 0f, animationSpec = tween(2200)) { t, _ -> rotation.ambient(t) }
  }
  return rotation
}

// Observe the parent so a drag can start over the centre button. Never consume a
// tap or a vertical scroll. After horizontal intent is clear, allow both axes.
internal fun Modifier.rotateGlobe(rotation: GlobeRotation, motion: Boolean) =
    pointerInput(rotation, motion) {
      coroutineScope {
        var momentum: Job? = null
        var lastTapTime = 0L
        var lastTapPosition = Offset.Zero
        val tracker = if (motion) VelocityTracker() else null
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val radius = size.height * GlobeDiameterFraction / 2f
          val center = Offset(size.width / 2f, size.height / 2f)
          if (radius <= 0f || (down.position - center).getDistanceSquared() > radius * radius)
              return@awaitEachGesture
          momentum?.cancel()
          val previousTap = lastTapTime
          lastTapTime = 0L
          val plainTap = !down.isConsumed
          tracker?.resetTracking()
          tracker?.addPosition(down.uptimeMillis, down.position)
          var dragging = false
          while (true) {
            val change = awaitPointerEvent().changes.singleOrNull() ?: break
            if (change.id != down.id || change.isConsumed) break
            tracker?.addPosition(change.uptimeMillis, change.position)
            if (!change.pressed) {
              if (dragging) {
                change.consume()
                if (tracker != null) {
                  val velocity = tracker.calculateVelocity()
                  momentum = launch { rotation.glide(velocity.x / radius, velocity.y / radius) }
                }
              } else if (
                  plainTap &&
                      change.uptimeMillis - down.uptimeMillis <
                          viewConfiguration.longPressTimeoutMillis
              ) {
                if (
                    previousTap != 0L &&
                        down.uptimeMillis - previousTap in
                            viewConfiguration.doubleTapMinTimeMillis..viewConfiguration
                                    .doubleTapTimeoutMillis &&
                        (down.position - lastTapPosition).getDistance() <
                            viewConfiguration.touchSlop * 4
                ) {
                  momentum = launch { rotation.reset(motion) }
                } else {
                  lastTapTime = change.uptimeMillis
                  lastTapPosition = change.position
                }
              }
              break
            }
            val move =
                if (dragging) change.position - change.previousPosition
                else {
                  val delta = change.position - down.position
                  val distance = delta.getDistance()
                  if (distance <= viewConfiguration.touchSlop) continue
                  if (abs(delta.y) >= abs(delta.x)) break
                  dragging = true
                  delta * (1 - viewConfiguration.touchSlop / distance)
                }
            change.consume()
            rotation.turn(move.x / radius, move.y / radius)
          }
        }
      }
    }
