# Diagramas de arquitectura

| Fuente | Qué muestra |
|---|---|
| `1-componentes.mmd` | Los tres clientes, la API con sus cuatro capas y la base de datos |
| `2-paquetes.mmd` | Los paquetes de `backend/app` y las dependencias permitidas entre capas |
| `3-despliegue.mmd` | El PC con el backend y SQLite, el navegador, el `.jar` y el celular con el `.apk` en la red local |
| `4-secuencia-sabor-agotado.mmd` | El empleado agota un sabor desde el móvil y el sabor sale de la carta web |

Cada `.mmd` tiene al lado su `.svg` y su `.png` exportados. Los mismos
diagramas están embebidos en [`../ARQUITECTURA.md`](../ARQUITECTURA.md), donde
GitHub los dibuja sin necesidad de las imágenes.

## Regenerar las imágenes

Con Node.js instalado, desde esta carpeta:

```bash
npx -y @mermaid-js/mermaid-cli@12.2.0 -i 1-componentes.mmd -o 1-componentes.svg -b white
npx -y @mermaid-js/mermaid-cli@12.2.0 -i 1-componentes.mmd -o 1-componentes.png -b white -s 2
```

(y lo mismo con los otros tres archivos). La primera vez Puppeteer descarga su
propio Chromium. Para usar el Chrome ya instalado, crea un `puppeteer.json`
con `{"executablePath": "C:/Program Files/Google/Chrome/Application/chrome.exe"}`
y agrega `-p puppeteer.json`. Las imágenes del repositorio se exportaron así,
con el tema `neutral` (`-c` con `{"theme": "neutral"}`).

Si cambias un `.mmd`, copia también su contenido al bloque `mermaid`
correspondiente de `ARQUITECTURA.md`.
