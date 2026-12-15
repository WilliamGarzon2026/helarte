package com.helarte.movil.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.helarte.movil.data.UrlServidor
import com.helarte.movil.viewmodel.AjustesViewModel
import com.helarte.movil.viewmodel.Conexion

/** Ajustes: a que direccion habla la app, y si alli responde la API. */
@Composable
fun PantallaAjustes(vm: AjustesViewModel) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val foco = LocalFocusManager.current

    // Al abrir, prueba la url guardada para que se vea de inmediato si funciona.
    val hayUrl = estado.urlGuardada.isNotEmpty()
    LaunchedEffect(hayUrl) {
        if (hayUrl && estado.conexion == Conexion.SinProbar) vm.probarGuardada()
    }

    val guardar = {
        foco.clearFocus()
        vm.guardarYProbar()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Encabezado("Ajustes")

        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Dirección de la API", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Escriba la IP del PC donde corre el backend de Helarte, en la red Wi-Fi " +
                    "del local, con el puerto 8000. Por ejemplo: ${UrlServidor.POR_DEFECTO}",
                style = MaterialTheme.typography.bodyMedium,
            )

            OutlinedTextField(
                value = estado.texto,
                onValueChange = vm::editar,
                label = { Text("URL de la API") },
                placeholder = { Text(UrlServidor.POR_DEFECTO) },
                singleLine = true,
                isError = estado.errorFormato != null,
                supportingText = estado.errorFormato?.let { { Text(it) } },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { guardar() }),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = guardar,
                enabled = estado.conexion != Conexion.Probando,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Guardar y probar conexión")
            }

            if (estado.urlGuardada.isNotEmpty()) {
                Text(
                    "Guardada: ${estado.urlGuardada}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            EstadoDeConexion(estado.conexion)

            Ayuda()
        }
    }
}

@Composable
private fun EstadoDeConexion(conexion: Conexion) {
    val (fondo, texto) = when (conexion) {
        is Conexion.Exitosa -> PistachoClara to PistachoOscuro
        is Conexion.Fallida -> FresaClara to FresaOscura
        else -> CremaOscura to ChocolateSuave
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = fondo, contentColor = texto),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            when (conexion) {
                Conexion.Probando -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = texto)
                is Conexion.Exitosa -> Icon(Icons.Filled.CheckCircle, contentDescription = null)
                is Conexion.Fallida -> Icon(Icons.Filled.Warning, contentDescription = null)
                Conexion.SinProbar -> {}
            }
            Text(
                when (conexion) {
                    Conexion.SinProbar -> "Conexión sin probar."
                    Conexion.Probando -> "Probando conexión…"
                    is Conexion.Exitosa -> conexion.mensaje
                    is Conexion.Fallida -> conexion.mensaje
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun Ayuda() {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("¿Qué IP escribo?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Punto("En el PC abra una terminal y ejecute ipconfig. Use la «Dirección IPv4» del adaptador Wi-Fi, por ejemplo 192.168.1.37.")
            Punto("El celular y el PC deben estar conectados a la misma red Wi-Fi.")
            Punto("En el PC, la API se inicia con: uvicorn app.main:app --host 0.0.0.0 --port 8000")
            Punto("Si Windows pregunta por el firewall, permita el acceso en redes privadas.")
            Punto("En el emulador de Android use http://10.0.2.2:8000: esa dirección apunta al PC que corre el emulador.")
        }
    }
}

@Composable
private fun Punto(texto: String) {
    Row {
        Text("•  ", style = MaterialTheme.typography.bodyMedium)
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}
