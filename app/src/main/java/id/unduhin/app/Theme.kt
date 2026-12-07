package id.unduhin.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Satu aksen (hijau tua) di atas dasar kertas hangat. Tema mengikuti sistem.
private val Light = lightColorScheme(
    primary = Color(0xFF1F6F5C), onPrimary = Color.White,
    secondaryContainer = Color(0xFFD7EBE4), onSecondaryContainer = Color(0xFF12453A),
    background = Color(0xFFF6F3EE), onBackground = Color(0xFF1C1B19),
    surface = Color(0xFFF6F3EE), onSurface = Color(0xFF1C1B19),
    surfaceVariant = Color(0xFFE8E3DA), onSurfaceVariant = Color(0xFF5E5A52),
    outline = Color(0xFF8F897E), outlineVariant = Color(0xFFD3CDC2), error = Color(0xFFB3261E),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF5CC4A8), onPrimary = Color(0xFF00382C),
    secondaryContainer = Color(0xFF1D4A3E), onSecondaryContainer = Color(0xFFCDEBE1),
    background = Color(0xFF151412), onBackground = Color(0xFFEDE9E2),
    surface = Color(0xFF151412), onSurface = Color(0xFFEDE9E2),
    surfaceVariant = Color(0xFF2A2825), onSurfaceVariant = Color(0xFFB5AFA4),
    outline = Color(0xFF8A857B), outlineVariant = Color(0xFF3A3733), error = Color(0xFFFFB4AB),
)
private val R8 = RoundedCornerShape(8.dp)

@Composable
fun UnduhinTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (isSystemInDarkTheme()) Dark else Light,
    shapes = Shapes(R8, R8, R8, R8, R8),
    content = content,
)
