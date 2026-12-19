package ir.flowfile.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Cyan = Color(0xFF18D5FF)
val Blue = Color(0xFF2E7BFF)
val Purple = Color(0xFF7B4DFF)
val Green = Color(0xFF19E3B1)
val Yellow = Color(0xFFFFC928)

val SendBrush = Brush.horizontalGradient(listOf(Cyan, Blue))
val RecvBrush = Brush.horizontalGradient(listOf(Blue, Purple))
val MainBrush = Brush.linearGradient(listOf(Cyan, Blue, Purple))

data class FC(
    val bg: Color, val card: Color, val card2: Color, val text: Color,
    val sub: Color, val line: Color, val dark: Boolean
)

val DarkC = FC(Color(0xFF070B24), Color(0xFF0F1640), Color(0xFF18235F), Color.White,
    Color(0xFF9AA6D6), Color(0xFF243074), true)
val LightC = FC(Color(0xFFF4F7FF), Color.White, Color(0xFFE6EEFF), Color(0xFF0B1030),
    Color(0xFF6B7599), Color(0xFFDDE4F7), false)

val LocalC = staticCompositionLocalOf { DarkC }

@Composable
fun GradBtn(brush: Brush, modifier: Modifier = Modifier, onClick: () -> Unit,
            content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(22.dp)).background(brush)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically, content = content
    )
}

@Composable
fun FCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(LocalC.current.card).padding(16.dp),
        content = content
    )
}
