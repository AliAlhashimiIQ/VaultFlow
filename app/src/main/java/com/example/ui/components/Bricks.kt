package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.DayState
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.Vault
import kotlin.math.ceil
import kotlin.math.floor

/** The app's one ornament, and it always carries data: a wall in running bond, read like text. */
private fun DrawScope.eachBrick(count: Int, perCourse: Int, gap: Float, courseHeight: Float, draw: (index: Int, topLeft: Offset, size: Size) -> Unit) {
    val brickWidth = (size.width - gap * (perCourse - 0.5f)) / (perCourse + 0.5f)
    val rtl = layoutDirection == LayoutDirection.Rtl
    for (i in 0 until count) {
        val course = i / perCourse
        val inset = if (course % 2 == 1) (brickWidth + gap) / 2 else 0f
        val x = inset + (i % perCourse) * (brickWidth + gap)
        draw(i, Offset(if (rtl) size.width - x - brickWidth else x, course * (courseHeight + gap)), Size(brickWidth, courseHeight))
    }
}

private fun wallHeight(count: Int, perCourse: Int, brick: Dp, gap: Dp): Dp {
    val courses = ceil(count / perCourse.toFloat()).toInt()
    return brick * courses + gap * (courses - 1)
}

private var wallShown = false

/** One brick per day of the budget month. Days over the limit are bare clay with a corner knocked off. */
@Composable
fun MonthWall(days: List<DayState>, description: String, modifier: Modifier = Modifier) {
    val c = Vault.colors
    val perCourse = 8
    val brick = 18.dp
    val gap = 4.dp
    val reduceMotion = LocalReduceMotion.current
    // The app's one entrance: the days so far are laid in order, once per launch.
    val built = days.count { it != DayState.AHEAD }.toFloat()
    val laid = remember { Animatable(if (reduceMotion || wallShown) Float.MAX_VALUE else 0f) }
    LaunchedEffect(Unit) {
        if (laid.value == 0f) {
            wallShown = true
            laid.animateTo(built + 1f, tween(650, delayMillis = 80, easing = FastOutSlowInEasing))
            laid.snapTo(Float.MAX_VALUE)
        }
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(wallHeight(days.size, perCourse, brick, gap))
            .clearAndSetSemantics { contentDescription = description }
    ) {
        val radius = CornerRadius(3.dp.toPx())
        eachBrick(days.size, perCourse, gap.toPx(), brick.toPx()) { i, to, size ->
            val amount = if (days[i] == DayState.AHEAD) 1f else (laid.value - i).coerceIn(0f, 1f)
            if (amount < 1f) drawRoundRect(c.brickAhead, to, size, radius)
            if (amount == 0f) return@eachBrick
            val at = to.copy(y = to.y - (1f - amount) * size.height * 0.8f)
            when (days[i]) {
                DayState.OVER -> drawPath(chipped(at, size), c.brickOver)
                DayState.INSIDE -> drawRoundRect(c.brickInside, at, size, radius)
                DayState.TODAY -> drawRoundRect(c.brickToday, at, size, radius)
                DayState.BEFORE -> drawRoundRect(c.brickAhead, at, size, radius, alpha = 0.4f)
                DayState.AHEAD -> drawRoundRect(c.brickAhead, at, size, radius)
            }
        }
    }
}

private fun chipped(at: Offset, size: Size): Path = Path().apply {
    val chip = size.height * 0.62f
    moveTo(at.x, at.y)
    lineTo(at.x + size.width - chip, at.y)
    lineTo(at.x + size.width - chip * 0.7f, at.y + chip * 0.55f)
    lineTo(at.x + size.width, at.y + chip)
    lineTo(at.x + size.width, at.y + size.height)
    lineTo(at.x, at.y + size.height)
    close()
}

const val GOAL_BRICKS = 40

/** A goal as a wall of [GOAL_BRICKS], built from the bottom up. New bricks drop in one after another. */
@Composable
fun GoalWall(progress: Float, color: Color, description: String, modifier: Modifier = Modifier, brick: Dp = 14.dp) {
    val c = Vault.colors
    val reduceMotion = LocalReduceMotion.current
    val target = floor(progress.coerceIn(0f, 1f) * GOAL_BRICKS + 0.0001f)
    val laid = remember { Animatable(target) }
    LaunchedEffect(target) {
        if (reduceMotion || target < laid.value) laid.snapTo(target)
        else laid.animateTo(target, tween((260 + 70 * (target - laid.value).toInt()).coerceAtMost(1100), easing = FastOutSlowInEasing))
    }
    val perCourse = 10
    val gap = 3.dp
    Canvas(
        modifier
            .fillMaxWidth()
            .height(wallHeight(GOAL_BRICKS, perCourse, brick, gap))
            .clearAndSetSemantics { contentDescription = description }
    ) {
        val radius = CornerRadius(2.5.dp.toPx())
        eachBrick(GOAL_BRICKS, perCourse, gap.toPx(), brick.toPx()) { i, at, size ->
            val rows = GOAL_BRICKS / perCourse
            val fromBottom = (rows - 1 - i / perCourse) * perCourse + i % perCourse
            val amount = (laid.value - fromBottom).coerceIn(0f, 1f)
            drawRoundRect(c.raised, at, size, radius)
            if (amount > 0f) {
                val drop = (1f - amount) * size.height
                scale(0.9f + 0.1f * amount, pivot = Offset(at.x + size.width / 2, at.y + size.height)) {
                    drawRoundRect(color, at.copy(y = at.y - drop), size, radius, alpha = amount)
                }
            }
        }
    }
}
