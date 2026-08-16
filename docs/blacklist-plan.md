# Plan: Blacklist de emisoras

## Objetivo

Permitir que el usuario (y la app automáticamente) bloquee emisoras que no funcionan
(404, 302/redirecciones rotas, formatos no soportados) para que dejen de aparecer en
las listas y se pueda intentar recuperarlas desde una pantalla dedicada.

## Decisiones de diseño

- **Persistencia**: tabla Room `blacklisted_stations` con `stationUuid` como PK.
  - Espejo del patrón de `favorites` (mismo módulo de BD, mismo `@Database`).
  - Se guardan datos mínimos (uuid + nombre + urlResolved + lastError + createdAt)
    para poder mostrar la lista sin tener que re-llamar a la API.
- **Cuándo blacklistear automáticamente** (solo errores "duros", no de red):
  - `PlaybackException` con `errorCodeName` que NO esté en la lista de errores de red.
  - Lista de errores que **NO** blacklistean: `ERROR_CODE_IO_*`, `ERROR_CODE_TIMEOUT`,
    `ERROR_CODE_NETWORK_*`, cualquier excepción cuya causa sea `UnknownHostException` /
    `ConnectException` / `SocketTimeoutException`.
  - Lista de errores que **SÍ** blacklistean: `ERROR_CODE_PARSING_*`,
    `ERROR_CODE_DECODER_*`, `ERROR_CODE_DECODING_*`, HTTP 404/410, "unsupported format".
  - Antes de blacklistear, comprobar conectividad (`ConnectivityManager`):
    - Si `!isOnline` → no blacklistear (probablemente el usuario está sin red).
  - Reintentar **1 vez** antes de blacklistear. Si el segundo intento también
    falla con error duro → blacklistear.
- **Undo**: Snackbar con acción "Deshacer" durante 8 s tras auto-blacklist.
- **Blacklist manual**: long-press sobre un `StationItem` → diálogo "Bloquear esta
  emisora" (sin comprobación de error, blacklist directo).
- **Auto-resume del último reproducido**: si la estación guardada en
  `LastPlayedStore` está blacklisteada, se borra y se queda en estado Idle
  (no se reproduce sola).
- **Favoritas**: una favorita blacklisteada se mantiene en favoritos pero
  NO se reproduce al pulsarla. El `PlayerScreen` muestra un banner "Esta
  emisora está bloqueada — [Quitar de la lista negra]".
- **Pantalla Blacklist**:
  - Ruta nueva `blacklist` en `Screen.kt`.
  - Accesible desde `IconButton` (`Icons.Default.Block`) en el `TopAppBar`
    de `HomeScreen` (al final de `actions`).
  - Lista de blacklisteadas con: nombre, favicon, fecha, último error.
  - Botón "Reintentar" por fila: si la API responde OK → quitar de blacklist.
  - Botón "Eliminar" por fila: quitar de blacklist definitivamente.
  - Vacía → `EmptyState("Ninguna emisora bloqueada")`.
- **Sin permisos nuevos** (la app ya tiene `INTERNET`). Si quisiéramos
  `NetworkCallback` reactivo añadiríamos `ACCESS_NETWORK_STATE`, pero la
  consulta puntual con `ConnectivityManager.activeNetwork` no lo requiere.

## Cambios concretos

### 1. Capa de datos

**`app/src/main/java/com/example/shoutcastplayer/data/db/BlacklistedStation.kt`** (nuevo)
- `@Entity(tableName = "blacklisted_stations")`
- Campos: `stationUuid: String @PrimaryKey`, `name`, `urlResolved`,
  `lastErrorCode: String?`, `createdAt: Long`.

**`app/src/main/java/com/example/shoutcastplayer/data/db/BlacklistDao.kt`** (nuevo)
- `observeAll(): Flow<List<BlacklistedStation>>`
- `observeUuids(): Flow<Set<String>>`
- `suspend fun getById(uuid: String): BlacklistedStation?`
- `suspend fun isBlacklisted(uuid: String): Boolean`
- `suspend fun insert(station: BlacklistedStation)`
- `suspend fun deleteById(uuid: String)`

**`app/src/main/java/com/example/shoutcastplayer/data/db/AppDatabase.kt`** (modificar)
- Añadir `BlacklistedStation::class` a `entities`.
- Bump `version = 2 → 3`.
- Añadir `abstract fun blacklistDao(): BlacklistDao`.
- `fallbackToDestructiveMigration()` se mantiene (proyecto aún sin datos
  reales en producción, según AGENTS.md).

**`app/src/main/java/com/example/shoutcastplayer/di/DatabaseModule.kt`** (modificar)
- Añadir `@Provides` para `BlacklistDao`.

**`app/src/main/java/com/example/shoutcastplayer/data/repository/RadioRepository.kt`** (modificar)
- Inyectar `BlacklistDao` en el constructor.
- Exponer:
  - `fun observeBlacklistedUuids(): Flow<Set<String>>`
  - `suspend fun isBlacklisted(uuid: String): Boolean`
  - `suspend fun addToBlacklist(station: StationDto, errorCode: String?)`
  - `suspend fun removeFromBlacklist(uuid: String)`
  - `suspend fun getBlacklistedById(uuid: String): BlacklistedStation?`
  - `suspend fun getStationFromBlacklist(uuid: String): StationDto?`
- Modificar `filterPlayableStations()` (líneas 29–36) para descartar también
  las blacklisteadas. Como la función no es `suspend` y no recibe un set,
  refactor: convertir a `suspend fun filterPlayableStations(...)` que
  internamente lee `blacklistDao` una vez por fetch. Alternativa: aceptar
  el `Set<String>` como parámetro y que el llamante lo obtenga. **Decisión
  final**: aceptar como parámetro para mantener la función pura y testeable.
  El `RadioRepository` resuelve el set en cada método público (`getTopStations`,
  `getStationsByTag`, `searchStations`, `getStationByUuid`) leyéndolo una
  sola vez con `blacklistDao.observeUuids().first()`.

### 2. Capa de player / viewmodel

**`app/src/main/java/com/example/shoutcastplayer/service/PlayerSessionManager.kt`** (modificar)
- En `onPlayerError` (línea 71) no blacklistea directamente; solo actualiza
  el `StateFlow<PlaybackException?>` como ya hace. La lógica de blacklist
  vive en `PlayerViewModel` para poder:
  - Acceder al `RadioRepository`.
  - Acceder al `ConnectivityManager`.
  - Mostrar Snackbar.
  - Reintentar 1 vez.

**`app/src/main/java/com/example/shoutcastplayer/ui/viewmodel/PlayerViewModel.kt`** (modificar)
- Inyectar `RadioRepository` y `@ApplicationContext` (ya lo hace la activity,
  pero el VM necesita el context para `ConnectivityManager`).
- Nuevo `StateFlow<SnackbarMessage?>` con `data class SnackbarMessage(val text: String, val action: String? = null, val undo: (() -> Unit)? = null)`.
- Nuevo método `private suspend fun tryPlayWithBlacklist(station: StationDto)`:
  1. Pre-check: si `repository.isBlacklisted(uuid)` → emitir Snackbar "Emisora
     bloqueada" + parar. No llamar a `player.play()`.
  2. `player.play()` y esperar a `playbackState == Ready` o `playerError`
     durante 5 s.
  3. Si error: si es error de red → emitir Snackbar "Sin conexión" y NO blacklistear.
  4. Si es error duro: reintentar 1 vez. Si vuelve a fallar con error duro
     y `isOnline()` → `repository.addToBlacklist(...)` + Snackbar con Undo.
- Modificar `playStation` y `playFavorite` para pasar por `tryPlayWithBlacklist`.
- Nuevo `fun undoLastBlacklist(uuid: String)` que llama a `repository.removeFromBlacklist`.
- Limpiar `lastPlayedUuid` en `LastPlayedStore` si se blacklistea
  automáticamente (para que `restoreLastPlayed` no la recupere).

### 3. Capa de UI

**`app/src/main/java/com/example/shoutcastplayer/ui/navigation/Screen.kt`** (modificar)
- Añadir `object Blacklist : Screen("blacklist")`.

**`app/src/main/java/com/example/shoutcastplayer/ui/navigation/AppNavigation.kt`** (modificar)
- Añadir `composable(Screen.Blacklist.route) { BlacklistScreen(...) }`.
- Plumb `SnackbarHostState`:
  - Crear un `val snackbarHostState = remember { SnackbarHostState() }` en
    el `Column` raíz.
  - Pasarlo a cada `Scaffold` de los screens vía un `CompositionLocal` o
    un parámetro de la `AppNavigation` (más explícito: añadir parámetro
    `snackbarHostState` y pasarlo a las lambdas de cada `composable`).
  - Conectar `PlayerViewModel.snackbarMessages` al `SnackbarHostState` con
    `LaunchedEffect` y `snackbarHostState.showSnackbar(...)`.

**`app/src/main/java/com/example/shoutcastplayer/ui/screens/BlacklistScreen.kt`** (nuevo)
- `Scaffold` con `TopAppBar` (`navigationIcon = ArrowBack`, título
  `R.string.blacklist_title`) y `LazyColumn` de filas.
- Cada fila: `StationItem` simplificado + `IconButton(Icons.Default.Refresh)` +
  `IconButton(Icons.Default.Delete)`. Tap en la fila → abrir detalle
  (`PlayerScreen` con la estación, si sigue blacklisteada el VM no la
  reproducirá).
- Reintentar: llama a `radioRepository.getStationByUuid(uuid)` → si 200 OK
  → `removeFromBlacklist` + Snackbar. Si falla → Snackbar "Sigue sin funcionar".
- Eliminar: `removeFromBlacklist` + Snackbar.

**`app/src/main/java/com/example/shoutcastplayer/ui/viewmodel/BlacklistViewModel.kt`** (nuevo)
- `StateFlow<LoadState<List<BlacklistedStation>>>`.
- `fun retry(uuid: String)` y `fun remove(uuid: String)`.
- Hilt `@HiltViewModel` con `RadioRepository` inyectado.

**`app/src/main/java/com/example/shoutcastplayer/ui/screens/HomeScreen.kt`** (modificar)
- Añadir `IconButton(Icons.Default.Block)` al final de `actions`
  (líneas 95–118) que llama a `navController.navigate(Screen.Blacklist.route)`.
- Añadir `snackbarHost = { SnackbarHost(snackbarHostState) }` al `Scaffold`.

**`app/src/main/java/com/example/shoutcastplayer/ui/components/StationItem.kt`** (modificar)
- Añadir `onLongClick: (() -> Unit)? = null` al signature.
- Envolver el `Card` en `combinedClickable(onClick, onLongClick)`.
- En `HomeScreen` y `FavoritesScreen`, pasar `onLongClick = { showBlockDialog = true }`.

**Diálogo de bloqueo manual** (nuevo composable, dentro de `StationItem.kt`
o `ui/components/BlockStationDialog.kt`):
- `AlertDialog` con texto "¿Bloquear 'nombre'?" + botones Cancelar / Bloquear.
- Al confirmar: `viewModel.addToBlacklist(station, errorCode = null)`.

**`app/src/main/java/com/example/shoutcastplayer/ui/screens/FavoritesScreen.kt`** (modificar)
- Si una favorita está en blacklist, mostrar `Row` con tinte gris y un
  banner "Bloqueada — Tocar para intentar" o un `IconButton` directo.
- `playerViewModel.playFavorite` ya no reproducirá si está blacklisteada;
  el Snackbar del VM se encargará.

**`app/src/main/java/com/example/shoutcastplayer/ui/screens/PlayerScreen.kt`** (modificar)
- Si la estación actual está blacklisteada, mostrar un `Banner` arriba con
  texto "Esta emisora está en la lista negra" + botón "Quitar". El VM
  expone `StateFlow<Boolean> isCurrentBlacklisted` derivado de
  `currentStation` + `repository.observeBlacklistedUuids()`.

### 4. Recursos

**`app/src/main/res/values/strings.xml`** (modificar)
- `blacklist_title` = "Emisoras bloqueadas"
- `blacklist_block` = "Bloquear"
- `blacklist_unblock` = "Desbloquear"
- `blacklist_empty` = "Ninguna emisora bloqueada"
- `blacklist_snackbar_added` = "Emisora bloqueada"
- `blacklist_snackbar_undo` = "Deshacer"
- `blacklist_snackbar_removed` = "Emisora desbloqueada"
- `blacklist_snackbar_retry_failed` = "Sigue sin funcionar"
- `blacklist_snackbar_blocked_playback" = "Esta emisora está bloqueada"
- `blacklist_block_dialog_title" = "¿Bloquear esta emisora?"
- `blacklist_block_dialog_text" = "Dejará de aparecer en las listas. Podrás desbloquearla desde el menú."

**`app/src/main/res/values-es/strings.xml`** (nuevo si no existe, o modificar)
- Traducciones al español de las anteriores.

## Tests (futuro, no en este PR)

- `RadioRepositoryFilterTest`: con un set de uuids blacklisteadas simulado,
  verificar que `filterPlayableStations` las descarta.
- `PlayerViewModelBlacklistTest`: con `PlaybackException` simulada, verificar
  que se llama a `addToBlacklist` solo si no es IO/timeout y `isOnline()`.

## Riesgos y mitigaciones

- **Race entre blacklist y reproducción**: si el usuario pulsa una estación
  y a los 100 ms la blacklistea, el VM podría ya haber llamado a `player.play()`.
  Mitigación: el VM chequea blacklist tanto antes como en el callback de error.
- **`fallbackToDestructiveMigration`** borra favoritos al subir a v3.
  Aceptable porque el proyecto está en desarrollo (AGENTS.md lo declara así).
  Si esto fuera producción, añadir `MIGRATION_2_3` que cree la tabla
  `blacklisted_stations` vacía.
- **Tamaño de la blacklist**: sin límite. Una tabla SQLite aguanta millones
  de filas, no es un problema práctico.
