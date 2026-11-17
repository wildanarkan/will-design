package com.willone.willdesign.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.willone.willdesign.core.designsystem.WdColors

/** Isometric cube mark, drawn in code (original artwork). */
@Composable
fun WdLogo(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w / 2, h / 2)
        val top = Offset(w / 2, h * 0.06f)
        val tl = Offset(w * 0.1f, h * 0.28f)
        val tr = Offset(w * 0.9f, h * 0.28f)
        val bl = Offset(w * 0.1f, h * 0.72f)
        val br = Offset(w * 0.9f, h * 0.72f)
        val bottom = Offset(w / 2, h * 0.94f)
        fun poly(p: List<Offset>) = Path().apply {
            moveTo(p[0].x, p[0].y)
            p.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        val roof = poly(listOf(top, tr, c, tl))
        val left = poly(listOf(tl, c, bottom, bl))
        val right = poly(listOf(tr, c, bottom, br))
        drawPath(roof, WdColors.Surface)
        drawPath(left, WdColors.IconContainer)
        drawPath(right, WdColors.Primary)
        val stroke = Stroke(width = w * 0.06f, join = StrokeJoin.Round)
        listOf(roof, left, right).forEach { drawPath(it, WdColors.TextPrimary, style = stroke) }
    }
}
