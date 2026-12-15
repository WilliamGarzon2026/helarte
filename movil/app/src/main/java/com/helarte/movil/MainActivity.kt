package com.helarte.movil

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.helarte.movil.ui.AppHelarte
import com.helarte.movil.ui.TemaHelarte
import com.helarte.movil.viewmodel.AjustesViewModel
import com.helarte.movil.viewmodel.ColaViewModel
import com.helarte.movil.viewmodel.SaboresViewModel

/** Unica actividad: todo lo demas son pantallas de Compose. */
class MainActivity : ComponentActivity() {

    private val app get() = application as HelarteApp

    private val cola: ColaViewModel by viewModels {
        viewModelFactory { initializer { ColaViewModel(app.repositorio) } }
    }
    private val sabores: SaboresViewModel by viewModels {
        viewModelFactory { initializer { SaboresViewModel(app.repositorio) } }
    }
    private val ajustes: AjustesViewModel by viewModels {
        viewModelFactory { initializer { AjustesViewModel(app.almacenDeUrl, app.repositorio) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TemaHelarte {
                AppHelarte(cola = cola, sabores = sabores, ajustes = ajustes)
            }
        }
    }
}
