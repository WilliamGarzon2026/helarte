package com.helarte.movil.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Donde queda guardada la direccion de la API entre una apertura y otra. */
interface AlmacenDeUrl {
    /** La url guardada, tal como se le muestra al empleado (sin barra final). */
    val url: Flow<String>

    suspend fun guardar(url: String)
}

private val Context.preferencias by preferencesDataStore(name = "ajustes")

/** Guarda la url en DataStore: sobrevive a cerrar la app y a reiniciar el telefono. */
class AlmacenDeUrlDataStore(private val contexto: Context) : AlmacenDeUrl {

    private val clave = stringPreferencesKey("url_api")

    override val url: Flow<String> =
        contexto.preferencias.data.map { it[clave] ?: UrlServidor.POR_DEFECTO }

    override suspend fun guardar(url: String) {
        contexto.preferencias.edit { it[clave] = url }
    }
}
