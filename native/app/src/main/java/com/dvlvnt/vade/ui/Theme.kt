package com.dvlvnt.vade.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.dvlvnt.vade.R

// Maaş Fişi'nin dünyası: mavi zemin, yazıcıdan çıkan kağıt fiş, nokta vuruşlu başlıklar, damgalar
object C {
    val blue = Color(0xFF2B2FE0)
    val blueDeep = Color(0xFF161A9E)
    val blueHi = Color(0xFF4A4FF7)
    val paper = Color(0xFFF3F5F2)
    val ink = Color(0xFF1B2230)
    val mute = Color(0xFF6A7384)
    val stamp = Color(0xFFE5322D)
    val ok = Color(0xFF0E8F58)
    val hl = Color(0xFFFFE45C)
    val printerTop = Color(0xFF232962)
    val printerBot = Color(0xFF0D1135)
    val led = Color(0xFF35E08B)
    val onBlueMute = Color(0xFFB9BDFF)
    val glass = Color(0x26FFFFFF)
    val line = Color(0x591B2230)
}

val Dot = FontFamily(Font(R.font.doto_800, FontWeight.ExtraBold), Font(R.font.doto_900, FontWeight.Black))
val Plex = FontFamily(
    Font(R.font.plex_regular, FontWeight.Normal), Font(R.font.plex_medium, FontWeight.Medium),
    Font(R.font.plex_semibold, FontWeight.SemiBold), Font(R.font.plex_bold, FontWeight.Bold),
)

object T {
    val brand = TextStyle(fontFamily = Dot, fontWeight = FontWeight.Black, fontSize = 30.sp, letterSpacing = 0.6.sp)
    val title = TextStyle(fontFamily = Dot, fontWeight = FontWeight.Black, fontSize = 34.sp, lineHeight = 36.sp, letterSpacing = 0.6.sp)
    val dotL = TextStyle(fontFamily = Dot, fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 32.sp)
    val dotM = TextStyle(fontFamily = Dot, fontWeight = FontWeight.Black, fontSize = 24.sp, lineHeight = 26.sp)
    // Nokta vuruşlu yazı yalnızca 24 sp ve üstünde; küçük boyutta okunaklı daktilo yazısı
    val dotS = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)
    val bodyM = TextStyle(fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp)
    val bodyB = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
    val small = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 17.sp)
    val smallM = TextStyle(fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, lineHeight = 17.sp)
    val btn = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    val h = TextStyle(fontFamily = Plex, fontWeight = FontWeight.Bold, fontSize = 17.sp)
}

@Composable
fun VadeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = C.blue, onPrimary = Color.White, background = C.blueDeep, surface = C.paper, onSurface = C.ink, secondary = C.hl),
        content = content,
    )
}
