# Tracker para Smartwatch Económicos

Aplicación Android de pruebas (Kotlin) para explorar comunicación bidireccional con smartwatches económicos conectados mediante **InfoWear**, sin necesidad de ingeniería inversa BLE.

## Modos de prueba incluidos

### Plan B: Botones de Música (`MediaSession`)
Activa un `ForegroundService` con `MediaSessionCompat` para recibir los 3 botones del control de música del smartwatch como entradas en tiempo real:
- **`⏯ Play / Pause`** → Opción 1
- **`⏭ Siguiente`** → Opción 2
- **`⏮ Anterior`** → Opción 3

Además, envía el texto de tu pregunta como título de pista (`METADATA_KEY_TITLE`) para ver si el reloj lo muestra en la pantalla de Música, y lo actualiza con la confirmación al recibir cada toque.

### Notificaciones personalizadas (`RemoteInput`)
Permite enviar notificaciones hacia el reloj (que InfoWear reenvía automáticamente cuando habilitas la app en *Notificaciones de apps*) y probar si algún modelo soporta `RemoteInput`.

## Cómo probar el Plan B

1. Descarga el último APK desde **Actions → Build Debug APK → Artifacts (`tracker-smartwatch-debug-apk`)**.
2. Instálalo en tu Android y abre **Tracker Smartwatch**.
3. Pulsa **Activar escucha de reloj (MediaSession)** (o **Vibrar reloj + Activar escucha**).
4. En tu smartwatch, abre la pantalla de **Música** y presiona `⏯`, `⏭` y `⏮`.
5. Verifica que cada botón aparezca en tiempo real en **Eventos recibidos del reloj**.
