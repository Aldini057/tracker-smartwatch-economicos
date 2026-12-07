# Tracker para Smartwatch Económicos

Aplicación Android de pruebas (Kotlin) para verificar si un smartwatch económico conectado mediante **InfoWear** (u otra app puente) puede **recibir notificaciones personalizadas y devolver respuestas rápidas** (`RemoteInput`) a nuestra propia app, sin necesidad de ingeniería inversa BLE.

## ¿Qué prueba esta app?

1. Envía una notificación con soporte de respuesta rápida (`RemoteInput`) en dos formatos:
   - **Estilo Chat (`MessagingStyle`)**: imita el comportamiento de WhatsApp/mensajería.
   - **Estilo Estándar**: notificación simple con acción `Responder`.
2. Captura cualquier respuesta enviada desde el reloj mediante un `BroadcastReceiver` (`ReplyReceiver`).
3. Registra en pantalla (con hora y formato) cada respuesta recibida para validar la comunicación bidireccional.

## Cómo probarlo en tu reloj

1. Descarga el APK generado desde la pestaña **Actions** → última ejecución de **Build Debug APK** → Artifact `tracker-smartwatch-debug-apk`.
2. Instala el APK en tu teléfono Android.
3. Abre **Tracker Smartwatch** y concede el permiso de notificaciones.
4. Abre **InfoWear** → *Notificaciones de aplicaciones* y activa **Tracker Smartwatch**.
5. Vuelve a **Tracker Smartwatch**, presiona **Enviar prueba** y responde desde tu smartwatch.
6. Verifica en la sección **Respuestas recibidas** si el texto elegido llegó a la app.

## Compilación automática (GitHub Actions)

Cada `push` a la rama `main` (o ejecución manual desde *Actions*) compila automáticamente `app-debug.apk` con JDK 17 y Gradle 8.7 y lo publica como artefacto descargable.
