# Configuración de Git y flujo de ramas

## Antes del primer commit: la identidad

Este paso va primero. Si haces el primer commit con la configuración global
actual de la máquina, los commits quedan a nombre de otra persona y corregirlos
después obliga a reescribir el historial.

**1. Mira quién está configurado ahora mismo:**

```bash
git config --global user.name
git config --global user.email
```

**2. Configura tu identidad SOLO para este repositorio.**

Hazlo desde dentro de la carpeta `helarte/`, sin `--global`. Así no tocas la
configuración global de la máquina y este proyecto queda a tu nombre:

```bash
git config user.name "Tu Nombre Completo"
git config user.email "tucorreo@universidad.edu.co"
```

**3. Verifica que quedó bien:**

```bash
git config user.email
```

Debe responder tu correo, no el de la otra persona.

### Sobre el correo y GitHub

GitHub atribuye un commit a una cuenta comparando el correo del commit con los
correos verificados de esa cuenta. Si no coinciden, el commit aparece sin foto
y sin enlace a tu perfil, aunque el nombre esté bien escrito.

Dos opciones:

- **Usar tu correo institucional.** Agrégalo en GitHub en Settings → Emails y
  verifícalo. Queda visible en el historial público.
- **Usar el correo privado de GitHub.** En Settings → Emails activa *Keep my
  email addresses private*. GitHub te da una dirección con la forma
  `12345678+usuario@users.noreply.github.com`. Esa es la que pones en
  `user.email`, y tu correo real nunca aparece en el repositorio.

La segunda es la que yo usaría: el repositorio va a ser público para que el
docente lo revise.

## Atribución en los commits

El archivo `.claude/settings.json` de este repositorio ya trae:

```json
{
  "attribution": { "commit": "", "pr": "" },
  "includeCoAuthoredBy": false
}
```

Con eso los commits salen limpios, sin líneas de `Co-Authored-By` ni de
`Generated with`. La clave `includeCoAuthoredBy` quedó obsoleta y se reemplazó
por `attribution`; va incluida por compatibilidad con versiones anteriores.

Revisa el primer commit antes de hacer push:

```bash
git log -1 --format=full
```

Si aparece alguna línea de atribución, se quita así:

```bash
git commit --amend
```

## Flujo de ramas

```
main      ← solo versiones que funcionan. De aquí sale la entrega.
  └── develop   ← el trabajo del día a día
```

**Crear el repositorio:**

```bash
cd helarte
git init -b main
git add .
git commit -m "chore: estructura inicial del proyecto"
```

**Conectar con GitHub.** Crea el repositorio vacío en GitHub (sin README, sin
`.gitignore`, sin licencia: ya los tienes acá) y luego:

```bash
git remote add origin https://github.com/TU-USUARIO/helarte.git
git push -u origin main
```

**Crear develop y trabajar ahí:**

```bash
git checkout -b develop
git push -u origin develop
```

De aquí en adelante todo el trabajo ocurre en `develop`.

**Pasar a main cuando un paso queda completo y las pruebas pasan:**

```bash
pytest                      # primero: que esté todo en verde
git checkout main
git merge develop
git push origin main
git checkout develop        # y de vuelta a trabajar
```

## Mensajes de commit

Usa prefijos consistentes. El historial es evidencia del proceso y el docente
puede mirarlo:

| Prefijo | Para qué |
| --- | --- |
| `feat:` | Funcionalidad nueva |
| `test:` | Pruebas nuevas o modificadas |
| `fix:` | Corrección de un error |
| `docs:` | Documentación |
| `refactor:` | Reorganización sin cambio de comportamiento |
| `chore:` | Configuración, dependencias, estructura |

Ejemplos reales de este proyecto:

```
test: pruebas del motor de precios
feat: motor de precios con toppings incluidos
feat: persistencia de sabores y toppings con SQLAlchemy
feat: endpoint de cotizacion
```

Si quieres que el historial cuente la historia TDD, haz dos commits por cada
funcionalidad: primero `test:` con las pruebas fallando, luego `feat:` con la
implementación que las pone en verde.

## Lo que nunca va al repositorio

El `.gitignore` ya cubre lo habitual, pero conviene saber por qué:

- Entornos virtuales (`.venv/`), carpetas `build/` y `target/`: se regeneran.
- Archivos `.env`, llaves y `.keystore`: son credenciales.
- `local.properties` de Android: contiene rutas de tu máquina.

Los **ejecutables sí van**: el enunciado exige que el `.jar` y el `.apk`
compilados estén en el repositorio. Súbelos en una carpeta `releases/` cuando
llegues al paso 8.
