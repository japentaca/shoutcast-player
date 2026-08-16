# Tracking del plan: Blacklist de emisoras

Estado de cada tarea del plan. Marcar `[x]` al completar, `[~]` si está en curso, `[ ]` pendiente.

## Fase 1 — Capa de datos

- [x] Crear `data/db/BlacklistedStation.kt` (entity con stationUuid PK, name, urlResolved, lastErrorCode, createdAt)
- [x] Crear `data/db/BlacklistDao.kt` (observeAll, observeUuids, getById, isBlacklisted, insert, deleteById)
- [x] Modificar `data/db/AppDatabase.kt`: añadir entity, bumpar version 2 → 3, declarar `blacklistDao()`
- [x] Modificar `di/DatabaseModule.kt`: provider para `BlacklistDao`
- [x] Modificar `data/repository/RadioRepository.kt`:
  - [x] Inyectar `BlacklistDao`
  - [x] Exponer `observeBlacklistedUuids()`
  - [x] Exponer `isBlacklisted(uuid)`, `addToBlacklist(...)`, `removeFromBlacklist(uuid)`, `getBlacklistedById(uuid)`
  - [x] Refactor `filterPlayableStations` para aceptar `Set<String>` de uuids blacklisteadas
  - [x] En `getTopStations`, `getStationsByTag`, `searchStations`, `getStationByUuid`: leer el set con `.first()` y pasarlo al filtro

## Fase 2 — Lógica de blacklist (VM + player)

- [x] Modificar `ui/viewmodel/PlayerViewModel.kt`:
  - [x] Inyectar `RadioRepository` y `ConnectivityManager` (vía `@ApplicationContext`)
  - [x] Añadir `SharedFlow<SnackbarMessage>` con soporte para Undo
  - [x] Implementar `handlePlaybackError` (sustituye al `tryPlayWithBlacklist` original — la espera a Ready/timeout se delega al `PlayerSessionManager` que ya emite `playerError` por StateFlow):
    - [x] Pre-check en `playStation`/`playFavorite`: si ya está blacklisteada → Snackbar + return
    - [x] Si `categorizeError(error) == NETWORK` → no blacklistear
    - [x] Si `categorizeError(error) == HARD` y `!isOnline()` → no blacklistear
    - [x] Si `HARD` + online → debounce 1.5s → `addToBlacklist` + Snackbar con Undo
  - [x] Enrutar `playStation` y `playFavorite` por la pre-check
  - [x] Añadir `addToBlacklist(station)` y `removeFromBlacklist(uuid)` para uso manual
  - [x] Añadir `StateFlow<Boolean> isCurrentBlacklisted` (combina `currentStation` con `repository.observeBlacklistedUuids()`)
  - [x] Limpiar `lastPlayedUuid` en `LastPlayedStore` si se blacklistea (auto y manual)
  - [x] `restoreLastPlayed` ahora chequea blacklist antes de recuperar
- [x] Añadir 15 strings nuevos en `values/strings.xml` y `values-en/strings.xml`

## Fase 3 — UI

- [x] Crear `ui/navigation/Screen.kt`: añadir `object Blacklist : Screen("blacklist")`
- [x] Modificar `ui/navigation/AppNavigation.kt`:
  - [x] Crear `SnackbarHostState` y pasarlo a Home/Favorites/Player
  - [x] `composable(Screen.Blacklist.route) { BlacklistScreen(...) }`
  - [x] `LaunchedEffect` para conectar `playerViewModel.snackbarMessages` y `blacklistViewModel.snackbarMessages` al host
- [x] Crear `ui/screens/BlacklistScreen.kt`: TopAppBar + LazyColumn de filas + retry + eliminar + fecha + errorCode
- [x] Crear `ui/viewmodel/BlacklistViewModel.kt`: stateIn sobre `observeAllBlacklisted` + retry + remove + addToBlacklist
- [x] Modificar `ui/screens/HomeScreen.kt`:
  - [x] Añadir `IconButton(Icons.Default.Block)` al final de `actions`
  - [x] Pasar `snackbarHostState` al `Scaffold` (con `SnackbarHost`)
  - [x] Pasar `onLongClick` a `StationItem` y mostrar `BlockStationDialog`
- [x] Modificar `ui/components/StationItem.kt`:
  - [x] Añadir `onLongClick: (() -> Unit)? = null` al signature
  - [x] Usar `combinedClickable` (de `androidx.compose.foundation.ExperimentalFoundationApi`)
  - [x] Tinte gris cuando `isBlacklisted=true`
- [x] Crear `ui/components/BlockStationDialog.kt` (AlertDialog de confirmación con nombre formateado en el texto)
- [x] Modificar `ui/screens/FavoritesScreen.kt`: pasa blacklistViewModel, onLongClick, click no-op si blacklisteada
- [x] Modificar `ui/screens/PlayerScreen.kt`: banner "Esta emisora está bloqueada" + botón Quitar
- [x] Exponer `playerViewModel.blacklistedUuids: StateFlow<Set<String>>` para que la UI pueda teñir filas

## Fase 4 — Recursos

- [x] `res/values/strings.xml`: añadir 15 strings nuevos (los que ya estaban del plan + `blacklist_block_dialog_text` con formato `%1$s`)
- [x] `res/values-en/strings.xml`: traducciones al inglés (el proyecto no usa `values-es` como recurso dedicado — el default `values/` ya está en español)

## Fase 5 — Verificación

- [x] `./gradlew.bat assembleDebug` — **BUILD SUCCESSFUL** (APK de 22 MB en `app/build/outputs/apk/debug/app-debug.apk`)
- [ ] Smoke test manual (requiere dispositivo):
  - [ ] Reproducir una estación buena → funciona, no se blacklistea
  - [ ] Reproducir una estación con URL rota → tras 1.5 s se blacklistea, aparece Snackbar con Deshacer
  - [ ] Pulsar Deshacer → vuelve a la lista, Snackbar "Emisora desbloqueada"
  - [ ] Apagar WiFi → reproducir una estación buena → no se blacklistea, sale error de red
  - [ ] Long-press sobre una estación → diálogo → confirmar → desaparece de la lista, Snackbar con Undo
  - [ ] Abrir pantalla Blacklist (icono Block en el TopAppBar de Home) → ver la blacklisteada → pulsar Reintentar → si API OK, sale de la lista
  - [ ] Marcar como favorita una blacklisteada → se queda en favoritos pero no se reproduce al pulsar (gris, click no-op)
  - [ ] Pantalla Player con favorita blacklisteada → banner rojo "Esta emisora está en la lista negra" + botón "Desbloquear"
  - [ ] Auto-resume tras cerrar y abrir la app con última reproducida blacklisteada → no se reproduce, se borra de `lastPlayed`

## Notas / blockers

_(espacio para anotar cualquier desviación del plan, dudas que aparezcan durante la implementación, o cosas que se descubran al codear)_

