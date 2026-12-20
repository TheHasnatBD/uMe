package com.lamidaz.ume.core.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.theme.UMeBrandPurple
import com.lamidaz.ume.core.theme.UMeBrandPurpleDeep

enum class UMeLogoVariant {
    /** Official #8C52FF rounded square badge with crisp white wordmark */
    BADGE,
    /** Minimal white wordmark on transparent background (for purple/dark surfaces) */
    WHITE,
    /** Minimal #8C52FF wordmark on transparent background (for light surfaces) */
    BRAND
}

// Exact vector paths from files/logo.svg, normalized to tight bounding box (x: 0..179.68, y: 0..74.84)
private const val LOGO_VIEWPORT_W = 179.68f
private const val LOGO_VIEWPORT_H = 74.84f

private const val PATH_U =
    "M 23.25 0.90625 L 22.84375 0.90625 C 15.414062 0.90625 10.222656 -0.539062 7.265625 -3.4375 " +
        "C 4.316406 -6.34375 2.84375 -11.613281 2.84375 -19.25 L 2.84375 -52.640625 L 23.25 -52.640625 Z " +
        "M 28.890625 0.90625 L 28.890625 -52.640625 L 49.25 -52.640625 L 49.25 -19.25 " +
        "C 49.25 -11.613281 47.769531 -6.34375 44.8125 -3.4375 " +
        "C 41.863281 -0.539062 36.691406 0.90625 29.296875 0.90625 Z"

private const val PATH_M =
    "M 60 0 L 44.75 -59.59375 L 48.546875 -73.9375 L 65.546875 -73.9375 L 84.296875 0 Z " +
        "M -1.953125 0 L 10.34375 -47.5 L 22.546875 0 Z " +
        "M 28.890625 0 L 13.59375 -59.59375 L 17.390625 -73.9375 L 34.390625 -73.9375 L 53.25 0 Z"

private const val PATH_E =
    "M 47.890625 -27.546875 L 29.203125 -27.546875 L 29.203125 -53.546875 " +
        "C 35.703125 -53.140625 40.414062 -50.910156 43.34375 -46.859375 " +
        "C 46.28125 -42.816406 47.796875 -36.378906 47.890625 -27.546875 Z " +
        "M 23.953125 -5.453125 L 24.203125 -5.40625 C 25.796875 -5.132812 27.046875 -5 27.953125 -5 " +
        "C 31.847656 -5 35.394531 -6.109375 38.59375 -8.328125 " +
        "C 41.789062 -10.546875 44.722656 -13.921875 47.390625 -18.453125 L 47.390625 -8.40625 " +
        "C 44.429688 -5.164062 41.332031 -2.800781 38.09375 -1.3125 " +
        "C 34.863281 0.164062 31.210938 0.90625 27.140625 0.90625 " +
        "C 18.941406 0.90625 12.609375 -1.453125 8.140625 -6.171875 " +
        "C 3.679688 -10.890625 1.453125 -17.566406 1.453125 -26.203125 " +
        "C 1.453125 -34.296875 3.429688 -40.75 7.390625 -45.5625 " +
        "C 11.359375 -50.382812 16.878906 -53.046875 23.953125 -53.546875 Z"

// Exact normalized offsets matching logo.svg (minX = 3.653, minY = 23.498)
private const val OFFSET_U_X = -2.844f
private const val OFFSET_M_X = 49.248f
private const val OFFSET_E_X = 131.786f
private const val OFFSET_BASELINE_Y = 73.938f

/**
 * Official uMe vector logo mark rendered directly from the original SVG paths.
 */
@Composable
fun UMeWordmark(
    modifier: Modifier = Modifier,
    color: Color = UMeBrandPurple
) {
    val pathU = remember { PathParser().parsePathString(PATH_U).toPath() }
    val pathM = remember { PathParser().parsePathString(PATH_M).toPath() }
    val pathE = remember { PathParser().parsePathString(PATH_E).toPath() }

    Canvas(
        modifier = modifier.aspectRatio(LOGO_VIEWPORT_W / LOGO_VIEWPORT_H)
    ) {
        val sx = size.width / LOGO_VIEWPORT_W
        val sy = size.height / LOGO_VIEWPORT_H
        val s = minOf(sx, sy)
        val dx = (size.width - LOGO_VIEWPORT_W * s) / 2f
        val dy = (size.height - LOGO_VIEWPORT_H * s) / 2f

        translate(left = dx, top = dy) {
            scale(scaleX = s, scaleY = s, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                translate(left = OFFSET_U_X, top = OFFSET_BASELINE_Y) {
                    drawPath(path = pathU, color = color)
                }
                translate(left = OFFSET_M_X, top = OFFSET_BASELINE_Y) {
                    drawPath(path = pathM, color = color)
                }
                translate(left = OFFSET_E_X, top = OFFSET_BASELINE_Y) {
                    drawPath(path = pathE, color = color)
                }
            }
        }
    }
}

@Composable
fun UMeLogoMark(
    size: Dp = 40.dp,
    variant: UMeLogoVariant = UMeLogoVariant.BADGE,
    modifier: Modifier = Modifier
) {
    when (variant) {
        UMeLogoVariant.BADGE -> {
            val corner = size * 0.28f
            val innerPad = size * 0.16f
            Box(
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(corner))
                    .background(
                        Brush.linearGradient(
                            listOf(UMeBrandPurple, UMeBrandPurpleDeep)
                        )
                    )
                    .padding(horizontal = innerPad),
                contentAlignment = Alignment.Center
            ) {
                UMeWordmark(
                    color = Color.White,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        UMeLogoVariant.WHITE -> {
            UMeWordmark(
                color = Color.White,
                modifier = modifier.size(width = size * 2.1f, height = size)
            )
        }
        UMeLogoVariant.BRAND -> {
            UMeWordmark(
                color = UMeBrandPurple,
                modifier = modifier.size(width = size * 2.1f, height = size)
            )
        }
    }
}
