package com.helarte.movil.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class UrlServidorTest {

    @Test
    fun `una url completa queda con barra final`() {
        assertEquals("http://192.168.1.100:8000/", UrlServidor.normalizar("http://192.168.1.100:8000"))
    }

    @Test
    fun `sin esquema se asume http`() {
        assertEquals("http://192.168.1.100:8000/", UrlServidor.normalizar("192.168.1.100:8000"))
    }

    @Test
    fun `la ip del emulador funciona igual que cualquier otra`() {
        assertEquals("http://10.0.2.2:8000/", UrlServidor.normalizar("  10.0.2.2:8000/  "))
    }

    @Test
    fun `se respeta https si el empleado lo escribe`() {
        assertEquals("https://helarte.ejemplo.co/", UrlServidor.normalizar("https://helarte.ejemplo.co"))
    }

    @Test
    fun `texto vacio o en blanco no es una url`() {
        assertNull(UrlServidor.normalizar(""))
        assertNull(UrlServidor.normalizar("   "))
    }

    @Test
    fun `basura no es una url`() {
        assertNull(UrlServidor.normalizar("http://"))
        assertNull(UrlServidor.normalizar("no es una url"))
        assertNull(UrlServidor.normalizar("ftp://192.168.1.100"))
    }

    @Test
    fun `el valor por defecto es solo un ejemplo de ip local`() {
        assertEquals("http://192.168.1.100:8000", UrlServidor.POR_DEFECTO)
        assertEquals("http://192.168.1.100:8000/", UrlServidor.normalizar(UrlServidor.POR_DEFECTO))
    }
}
