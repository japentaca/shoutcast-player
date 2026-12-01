# Publicación en Google Play — Estado y pasos a seguir

> Notas para retomar la publicación más adelante. Actualizado: agosto 2026.

## Estado actual

- **App**: `dev.jape.shoutcastplayer` (idioma por defecto: `es-419`)
- **Versión**: `versionCode 3` / `versionName 1.2` (en `app/build.gradle.kts`)
- **AAB firmado**: `app/build/outputs/bundle/release/app-release.aab`
- **Credencial de API**: `app-autloation-ad98119b68e5.json` (gitignored, NO commitear)
  - Cuenta de servicio: `agente-local-playstore@app-autloation.iam.gserviceaccount.com`
- **Datos de contacto cargados**: `japedev@gmail.com`, `https://jape.com.ar`, teléfono (ya configurado)
- **Release de closed testing (alpha)**: `versionCode 3` commiteado como **borrador**
- **Requisitos de Play Console ya completados**: categoría, content rating, data safety, público objetivo, política de privacidad

## Requisito bloqueante de Google (política para cuentas personales nuevas)

Desde noviembre 2023, las **cuentas de desarrollador personales nuevas** deben hacer una
**prueba cerrada (closed testing)** con **al menos 20 testers** suscriptos durante
**14 días consecutivos** antes de poder publicar en producción.

> Esto es lo que obliga a crear el track "Closed testing - Alpha". No es un error de
> configuración. Alternativa: verificar la cuenta como **organización/empresa** (D-U-N-S)
> para saltarse el requisito.

## Pasos pendientes

1. Conseguir **20+ testers** (emails o un Google Group).
2. Agregarlos en el track Closed testing:
   - UI: Play Console → Closed testing → pestaña **Testers**.
   - O por API: pasar los emails (ver "Agregar testers por API" abajo).
3. **Desplegar el release** en closed testing (UI: "Start rollout to closed testing").
   - Nota: en una app nueva el rollout de closed testing solo se hace desde la UI.
4. Mantener 20+ testers suscriptos **14 días seguidos**.
5. Aparece **"Solicitar acceso a producción"** en Play Console → completar y esperar revisión.

## Cómo publicar (script `tools/publish.py`)

```bash
# Compilar el AAB firmado
./gradlew.bat bundleRelease

# Subir y crear release en producción (cuando ya esté habilitado)
python tools/publish.py --track production --notes "Notas de la versión"
```

Opciones del script:

| Flag | Descripción |
|---|---|
| `--track` | `production` / `alpha` / `beta` / `internal` (default `production`) |
| `--aab` | ruta del AAB (default `app/build/outputs/bundle/release/app-release.aab`) |
| `--notes` | notas de la versión |
| `--language` | idioma de las notas (default `es-419`) |
| `--status` | `completed` / `draft` / `inProgress` / `halted` (default `completed`) |
| `--phone` / `--email` / `--website` | actualiza datos de contacto |
| `--dry-run` | sube el AAB pero NO hace commit |

## Agregar testers por API (opcional)

Sin script dedicado todavía; usar el endpoint `edits.testers`:

```
PUT /androidpublisher/v3/applications/dev.jape.shoutcastplayer/edits/{editId}/testers/alpha
{"groups": ["email1@gmail.com", "email2@gmail.com", ...]}
```

(seguido de `POST .../edits/{editId}:commit`). Se puede pedir que se agregue al script.

## Gotchas técnicos (aprendidos)

- La subida de AAB usa la URL con prefijo **`/upload/`**:
  `https://androidpublisher.googleapis.com/upload/androidpublisher/v3/.../bundles?uploadType=media`
- `edits.details` (update) **debe incluir `defaultLanguage`** (`es-419`), si no el commit
  falla con "default language not supported".
- `versionCode` **nunca se reutiliza**: al publicar una versión nueva, bump de
  `versionCode` (y `versionName`) en `app/build.gradle.kts`. Los usados: 1 (internal), 2 (quemado), 3 (alpha).
- En una app en estado "draft", la API solo permite crear releases con `status: draft`;
  el `completed` para producción/closed testing en app nueva se hace desde la UI.
