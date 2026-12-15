/**
 * Armador de helados de Helarte.
 *
 * Este script NO calcula precios. Cada vez que el cliente cambia algo, le
 * pregunta el precio al servidor (POST /api/cotizar) y muestra lo que
 * responde, incluidos los mensajes de las reglas de negocio. Asi la formula
 * existe una sola vez, en Python, como exige la arquitectura.
 *
 * JavaScript nativo, sin frameworks ni dependencias.
 */
"use strict";

(() => {
  const catalogo = JSON.parse(document.getElementById("catalogo").textContent);
  const indexar = (lista) => new Map(lista.map((elemento) => [elemento.id, elemento]));
  const presentaciones = indexar(catalogo.presentaciones);
  const sabores = indexar(catalogo.sabores);
  const toppings = indexar(catalogo.toppings);

  const $ = (id) => document.getElementById(id);
  const vista = {
    sabores: $("sabores"),
    toppings: $("toppings"),
    presentacion: $("resumen-presentacion"),
    bolas: $("resumen-bolas"),
    listaToppings: $("resumen-toppings"),
    precio: $("precio"),
    mensaje: $("mensaje"),
    pedir: $("pedir"),
    confirmacion: $("confirmacion"),
  };

  /** Lo que el cliente ha elegido. `bolas` lleva un id de sabor por bola. */
  const estado = {
    presentacionId: catalogo.presentaciones.length ? catalogo.presentaciones[0].id : null,
    bolas: [],
    toppings: [],
  };

  /** Si el ultimo precio mostrado vino del servidor sin errores. */
  let precioValido = false;
  /** Numero de la ultima consulta: las respuestas viejas se descartan. */
  let ultimaConsulta = 0;
  let temporizador = null;

  // --- Utilidades -----------------------------------------------------------

  /** Formatea pesos igual que el servidor: 6000 -> $6.000, 2750.5 -> $2.750,50. */
  function pesos(valor) {
    const [entero, decimales] = Number(valor).toFixed(2).split(".");
    const conPuntos = entero.replace(/\B(?=(\d{3})+(?!\d))/g, ".");
    return "$" + conPuntos + (decimales === "00" ? "" : "," + decimales);
  }

  /** El helado en el formato que espera la API. */
  function heladoActual() {
    return {
      presentacion_id: estado.presentacionId,
      sabores: [...estado.bolas],
      toppings: [...estado.toppings],
    };
  }

  /** Envia JSON al servidor y devuelve { ok, datos } sin lanzar en errores HTTP. */
  async function enviar(metodo, url, cuerpo) {
    const respuesta = await fetch(url, {
      method: metodo,
      headers: { "Content-Type": "application/json", Accept: "application/json" },
      body: JSON.stringify(cuerpo),
    });
    let datos = null;
    try {
      datos = await respuesta.json();
    } catch {
      datos = null;
    }
    return { ok: respuesta.ok, datos };
  }

  /** El mensaje legible de una respuesta de error de la API. */
  function mensajeDeError(datos) {
    if (datos && typeof datos.detail === "string") return datos.detail;
    return "No pudimos procesar tu helado. Intenta de nuevo.";
  }

  // --- Precio en vivo -------------------------------------------------------

  /** Agenda una cotizacion; si el cliente sigue tocando, solo sale la ultima. */
  function cotizarPronto() {
    precioValido = false;
    vista.precio.classList.add("precio__valor--cargando");
    actualizarBotonPedir();
    clearTimeout(temporizador);
    temporizador = setTimeout(cotizar, 120);
  }

  async function cotizar() {
    const numero = ++ultimaConsulta;
    try {
      const { ok, datos } = await enviar("POST", "/api/cotizar", heladoActual());
      if (numero !== ultimaConsulta) return; // llego tarde: ya hay una consulta mas nueva
      if (ok) {
        mostrarPrecio(datos.precio, "");
      } else {
        mostrarPrecio(null, mensajeDeError(datos));
      }
    } catch {
      if (numero !== ultimaConsulta) return;
      mostrarPrecio(null, "Sin conexión con la heladería. Revisa tu red e intenta de nuevo.");
    }
  }

  function mostrarPrecio(precio, mensaje) {
    precioValido = precio !== null;
    vista.precio.textContent = precioValido ? pesos(precio) : "—";
    vista.precio.classList.remove("precio__valor--cargando");
    vista.mensaje.textContent = mensaje;
    actualizarBotonPedir();
  }

  function actualizarBotonPedir() {
    vista.pedir.disabled = !precioValido;
  }

  // --- Dibujo ---------------------------------------------------------------

  /** Vuelve a pintar contadores y resumen a partir del estado. */
  function pintar() {
    const presentacion = presentaciones.get(estado.presentacionId);
    const lleno = presentacion ? estado.bolas.length >= presentacion.max_bolas : true;

    // Contadores de cada sabor. El "+" se apaga al llegar al maximo para guiar
    // al cliente; la regla de verdad la sigue aplicando el servidor.
    for (const fila of vista.sabores.querySelectorAll(".sabor")) {
      const id = Number(fila.dataset.id);
      const cantidad = estado.bolas.filter((bola) => bola === id).length;
      fila.querySelector(".contador__valor").textContent = String(cantidad);
      fila.querySelector('[data-accion="quitar"]').disabled = cantidad === 0;
      fila.querySelector('[data-accion="agregar"]').disabled = lleno;
      fila.classList.toggle("sabor--elegido", cantidad > 0);
    }

    // Resumen.
    vista.presentacion.textContent = presentacion ? presentacion.nombre : "";

    vista.bolas.replaceChildren(
      ...(estado.bolas.length
        ? estado.bolas.map((id, posicion) =>
            elemento("li", `Bola ${posicion + 1} · ${sabores.get(id).nombre}`))
        : [elemento("li", "Agrega al menos una bola", "resumen__vacio")])
    );

    vista.listaToppings.replaceChildren(
      ...estado.toppings.map((id) => elemento("li", toppings.get(id).nombre))
    );
  }

  function elemento(etiqueta, texto, clase) {
    const nodo = document.createElement(etiqueta);
    nodo.textContent = texto;
    if (clase) nodo.className = clase;
    return nodo;
  }

  function cambio() {
    vista.confirmacion.hidden = true;
    pintar();
    cotizarPronto();
  }

  // --- Eventos --------------------------------------------------------------

  for (const opcion of document.querySelectorAll('input[name="presentacion"]')) {
    opcion.addEventListener("change", () => {
      estado.presentacionId = Number(opcion.value);
      cambio();
    });
  }

  vista.sabores.addEventListener("click", (evento) => {
    const boton = evento.target.closest("button[data-accion]");
    if (!boton) return;
    const id = Number(boton.closest(".sabor").dataset.id);
    if (boton.dataset.accion === "agregar") {
      estado.bolas.push(id);
    } else {
      const ultima = estado.bolas.lastIndexOf(id);
      if (ultima !== -1) estado.bolas.splice(ultima, 1);
    }
    cambio();
  });

  vista.toppings.addEventListener("change", (evento) => {
    const casilla = evento.target;
    if (casilla.name !== "topping") return;
    const id = Number(casilla.value);
    if (casilla.checked) {
      estado.toppings.push(id);
    } else {
      estado.toppings = estado.toppings.filter((elegido) => elegido !== id);
    }
    cambio();
  });

  vista.pedir.addEventListener("click", async () => {
    vista.pedir.disabled = true;
    try {
      const { ok, datos } = await enviar("POST", "/api/pedidos", { lineas: [heladoActual()] });
      if (!ok) {
        mostrarPrecio(null, mensajeDeError(datos) + " Recarga la página para ver la carta actualizada.");
        return;
      }
      reiniciar();
      vista.confirmacion.textContent =
        `¡Listo! Tu pedido ${datos.codigo} quedó registrado por ${pesos(datos.total)}. ` +
        "Muestra este código en el mostrador.";
      vista.confirmacion.hidden = false;
    } catch {
      mostrarPrecio(null, "Sin conexión con la heladería. Tu pedido no se registró.");
    }
  });

  /** Deja el armador listo para el siguiente helado. */
  function reiniciar() {
    estado.bolas = [];
    estado.toppings = [];
    for (const casilla of vista.toppings.querySelectorAll('input[name="topping"]')) {
      casilla.checked = false;
    }
    pintar();
    cotizarPronto();
  }

  pintar();
  cotizarPronto();
})();
