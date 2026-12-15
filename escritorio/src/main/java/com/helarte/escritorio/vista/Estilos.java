package com.helarte.escritorio.vista;

import javafx.css.PseudoClass;

/** Pseudoclases CSS compartidas por las pantallas. */
final class Estilos {

    /** Un valor que el administrador cambio y todavia no guardo. */
    static final PseudoClass MODIFICADO = PseudoClass.getPseudoClass("modificado");

    /** Un sabor marcado como agotado. */
    static final PseudoClass AGOTADO = PseudoClass.getPseudoClass("agotado");

    private Estilos() {}
}
