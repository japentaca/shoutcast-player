# Captura de screenshots para Play Store

Script automatizado para tomar los 5 screenshots principales de la app con `adb`.

## Requisitos

- `adb` en el PATH
- Device físico con USB debugging, o emulador corriendo
- App de debug instalada (`adb install -r app\build\outputs\apk\debug\app-debug.apk`)

## Uso básico

```powershell
# Device por defecto (único conectado), tema oscuro
.\tools\screenshots\capture.ps1

# Device específico por serial
.\tools\screenshots\capture.ps1 -Device emulator-5554

# Tema claro
.\tools\screenshots\capture.ps1 -Theme light

# Carpeta de salida custom
.\tools\screenshots\capture.ps1 -OutDir store-assets\en
```

Los screenshots se guardan como `screenshots\01-home.png`, `02-player.png`, etc.

## Qué hace

Antes de capturar, fuerza el tema (claro/oscuro/auto) y lanza la app en frío. Luego, con coordenadas relativas a la pantalla detectada (`adb shell wm size`):

1. **01-home**: Home con la lista "Top voted" cargada.
2. **02-player**: Toca la primera estación de la lista y captura el reproductor en pantalla completa.
3. **03-categories**: Vuelve a Home, toca el ícono ☰ (Categorías) en la TopAppBar.
4. **04-favorites**: Vuelve a Home, toca el ícono ❤ (Favoritos).
5. **05-blacklist**: Vuelve a Home, toca el ícono ⛔ (Lista negra).

## Ajustar coordenadas

Si las capturas no muestran la pantalla correcta, los toques de los íconos de la TopAppBar usan fracciones de pantalla (0-1). Los valores por defecto apuntan al centro de cada botón en un device 720×1608 (density 300). Para otros tamaños, ajustá los siguientes puntos de referencia:

| Botón | X (frac) | Y (frac) | Verificado en 720×1608 |
|---|---|---|---|
| Estación (lista) | 0.50 | 0.28 | (645, 446) |
| Categorías (☰) | 0.68 | 0.075 | (488, 120) |
| Favoritos (❤) | 0.80 | 0.075 | (578, 120) |
| Blacklist (⛔) | 0.93 | 0.075 | (668, 120) |

> En devices con notch o status bar más alta, subí la Y a `0.10`. Los toques a `y=0.04` caen en la status bar y abren el panel de notificaciones.

Si tu device tiene notch, agujero en pantalla o status bar más gruesa, ajustá `0.04` por algo entre `0.05` y `0.08`.

Para encontrar las coordenadas exactas usá:
```bash
adb shell uiautomator dump
adb pull /sdcard/window_dump.xml
```
Y buscá los `bounds="[x1,y1][x2,y2]"` del elemento que querés tocar.

## Tips para screenshots que vendan

- **Pre-poblá favoritos** tocando 3-5 estrellas en la Home antes de correr el script. La pantalla de Favoritos se ve vacía si no hay nada.
- **Tema oscuro** es el más impactante para Play Store. Si tu app tiene buen contraste, ese va primero.
- **No muestres loading states**: esperá a que las listas terminen de cargar (3-5 segundos suele bastar). Si ves spinners, aumentá el `Wait-Ms` dentro de `Launch-App`.
- **Status bar limpia**: si podés, poné la hora en `12:34` y todos los iconos de sistema en estado "tranquilo" (sin notificaciones, sin batería baja).
- **Tomá 6-8 capturas** (el máximo que acepta Play Store). Después de las 5 automáticas, hacé:
  - Captura adicional con la mini-player visible al pie del Home
  - Captura con un resultado de búsqueda (tocar la search bar, escribir "jazz", esperar)

## Validar antes de subir

Play Store acepta screenshots entre **320 y 3840 px** en cada lado. Lo más común es 1080×1920 o 1080×2400, que es lo que vas a obtener en la mayoría de devices modernos. Si querés forzar un tamaño concreto, podés redimensionar con:

```powershell
# PowerShell + System.Drawing (no requiere instalar nada)
Add-Type -AssemblyName System.Drawing
$img = [System.Drawing.Image]::FromFile("screenshots\01-home.png")
$img.Save("screenshots\01-home.png", [System.Drawing.Imaging.ImageFormat]::Png)
```

O más fácil: abrí cada PNG en Paint / GIMP / Photoshop y exportá a 1080×1920 si tu device dio otra resolución.
