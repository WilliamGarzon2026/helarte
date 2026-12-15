package com.helarte.movil

import android.app.Application
import com.helarte.movil.data.AlmacenDeUrl
import com.helarte.movil.data.AlmacenDeUrlDataStore
import com.helarte.movil.data.RepositorioHelarte
import com.helarte.movil.data.UrlServidor
import kotlinx.coroutines.flow.first

/**
 * Raiz de composicion: arma las dependencias una vez por proceso. La url de
 * la API no esta aqui: se lee del almacen en cada peticion.
 */
class HelarteApp : Application() {

    lateinit var almacenDeUrl: AlmacenDeUrl
        private set

    lateinit var repositorio: RepositorioHelarte
        private set

    override fun onCreate() {
        super.onCreate()
        almacenDeUrl = AlmacenDeUrlDataStore(this)
        repositorio = RepositorioHelarte(urlBase = {
            UrlServidor.normalizar(almacenDeUrl.url.first())
                ?: UrlServidor.normalizar(UrlServidor.POR_DEFECTO)!!
        })
    }
}
