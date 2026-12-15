package com.helarte.movil.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.helarte.movil.modelo.EstadoPedido
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/* Los mismos colores de la carta web (estaticos/css/helarte.css). */
val Crema = Color(0xFFFBF5EC)
val CremaOscura = Color(0xFFF3E8D8)
val Papel = Color(0xFFFFFDF9)
val Chocolate = Color(0xFF3B2418)
val ChocolateSuave = Color(0xFF6F5446)
val Fresa = Color(0xFFC93F57)
val FresaOscura = Color(0xFFA8304A)
val FresaClara = Color(0xFFFBE3E7)
val Pistacho = Color(0xFF7FA36B)
val PistachoOscuro = Color(0xFF4E7040)
val PistachoClara = Color(0xFFE6EFDF)
val Vainilla = Color(0xFFF1DFB4)
val Borde = Color(0xFFE6D7C3)

private val colores = lightColorScheme(
    primary = Fresa,
    onPrimary = Color.White,
    primaryContainer = FresaClara,
    onPrimaryContainer = FresaOscura,
    secondary = Pistacho,
    onSecondary = Color.White,
    secondaryContainer = PistachoClara,
    onSecondaryContainer = PistachoOscuro,
    background = Crema,
    onBackground = Chocolate,
    surface = Papel,
    onSurface = Chocolate,
    surfaceVariant = CremaOscura,
    onSurfaceVariant = ChocolateSuave,
    surfaceContainer = CremaOscura,
    outline = Color(0xFFB8A48E),
    outlineVariant = Borde,
    error = FresaOscura,
)

@Composable
fun TemaHelarte(contenido: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colores, content = contenido)
}

/** Fondo y texto de la etiqueta de cada estado. */
fun coloresDeEstado(estado: EstadoPedido): Pair<Color, Color> = when (estado) {
    EstadoPedido.RECIBIDO -> Vainilla to Chocolate
    EstadoPedido.EN_PREPARACION -> FresaClara to FresaOscura
    EstadoPedido.LISTO -> PistachoClara to PistachoOscuro
    EstadoPedido.ENTREGADO -> CremaOscura to ChocolateSuave
}

private val formatoPesos = NumberFormat.getIntegerInstance(Locale("es", "CO"))

/** 19800 -> "$19.800". */
fun pesos(valor: BigDecimal): String = "$" + formatoPesos.format(valor)

/** "2026-12-14T10:15:30.123456" -> "10:15". */
fun hora(creadoEn: String): String =
    runCatching { LocalDateTime.parse(creadoEn).format(DateTimeFormatter.ofPattern("HH:mm")) }
        .getOrDefault("")
