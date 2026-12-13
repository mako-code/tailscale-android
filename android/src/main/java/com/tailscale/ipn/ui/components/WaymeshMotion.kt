// Copyright (c) Waymesh contributors
// SPDX-License-Identifier: BSD-3-Clause

package com.tailscale.ipn.ui.components

import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.tailscale.ipn.ui.theme.motionAllowed
import kotlin.math.PI
import kotlin.math.sin

internal val WaymeshEase = CubicBezierEasing(.2f, .82f, .22f, 1f)
internal val WaymeshGlide = CubicBezierEasing(.25f, .04f, .16f, 1f)

// NavHost and LazyColumn restore this marker only when a previously
// composed scene returns. No state write or extra composition on entry.
private val SeenScene = Saver<Boolean, Boolean>(save = { true }, restore = { true })

private object Settled : State<Float> {
  override val value = 1f
}

// Subscribe once per new scene. A Back preview needs no animation job,
// lifecycle observer or per-row entrance layers.
@Composable
internal fun sceneClock(duration: Int): State<Float> {
  if (rememberSaveable(saver = SeenScene) { false }) return Settled
  val lifecycle = LocalLifecycleOwner.current.lifecycle.currentStateAsState()
  val visible by
      remember(lifecycle) { derivedStateOf { lifecycle.value.isAtLeast(Lifecycle.State.STARTED) } }
  val enabled = visible && motionAllowed()
  val clock = remember { Animatable(if (enabled) 0f else 1f) }
  LaunchedEffect(enabled) {
    if (enabled && clock.value < 1f) clock.animateTo(1f, tween(duration, easing = LinearEasing))
    else if (clock.value < 1f) clock.snapTo(1f)
  }
  return clock.asState()
}

// Only animate a new connection or route. Returning from a details screen,
// scrolling a row back into view, and resuming the app are not new events.
@Composable
internal fun eventClock(
    duration: Int,
    motion: Boolean,
    active: Boolean,
    target: Any?,
): State<Float> {
  val played = rememberSaveable(active, target) { mutableStateOf(false) }
  val clock =
      remember(active, target) { Animatable(if (active && motion && !played.value) 0f else 1f) }
  LaunchedEffect(active, target, motion) {
    if (active && motion && !played.value) {
      played.value = true
      if (clock.value != 0f) clock.snapTo(0f)
      clock.animateTo(1f, tween(duration, easing = LinearEasing))
    } else clock.snapTo(1f)
  }
  return clock.asState()
}

internal fun Float.stage(start: Float, length: Float): Float =
    WaymeshEase.transform(((this - start) / length).coerceIn(0f, 1f))

internal fun Modifier.liftIn(clock: State<Float>, start: Float, travel: Int = 20): Modifier {
  if (clock === Settled) return this
  return graphicsLayer {
    val p = clock.value.stage(start, .51f)
    alpha = p
    translationY = (1 - p) * travel.dp.toPx()
  }
}

internal fun popScale(t: Float): Float {
  val p = t.coerceIn(0f, 1f)
  return .74f + .26f * WaymeshEase.transform(p) + .064f * sin(PI.toFloat() * p)
}
