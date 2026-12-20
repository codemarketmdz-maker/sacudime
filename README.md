# Sacudime 1.2 — CodeMarket

Proyecto Android nativo en Kotlin. Compilación mediante GitHub Actions.

## Compilar
1. Subí el contenido del ZIP a tu repositorio GitHub (reemplazando los archivos anteriores).
2. Abrí **Actions**.
3. Ejecutá **Compilar APK Sacudime**.
4. Descargá el artefacto `Sacudime-APK`.

## Cambios de esta versión
- Identidad visual azul/amarillo basada en el logo completo; pantalla renovada con tarjetas, botones y animaciones de entrada/toque.
- Logo ampliado para que no aparezca cortado.
- Configuración de acciones para 1, 2 o 3 sacudidas.
- Sensibilidad continua: suave, normal y fuerte; valor inicial suave.
- Ventana de conteo para ejecutar la acción después de completar la secuencia.
- Linterna directa.
- Cámara: intenta encender la pantalla y abrir la cámara; Android/MIUI puede bloquear el inicio de otra actividad desde segundo plano y en ese caso se muestra notificación alternativa.
- Otras aplicaciones: solo intenta abrirlas cuando la pantalla está encendida y el dispositivo desbloqueado. Si está bloqueado, no abre la app.
- Información de CodeMarket y WhatsApp 2615117220.

## Limitaciones importantes
Android restringe la apertura de actividades desde segundo plano, especialmente cuando el dispositivo está bloqueado. El bloqueo de pantalla no se elimina ni se evita. El permiso de despertar pantalla no garantiza que todos los fabricantes permitan abrir la cámara externa; depende de la versión de Android, MIUI y permisos/ajustes del teléfono.

La detección con pantalla apagada utiliza acelerómetro y un bloqueo parcial de CPU mientras la vigilancia está activa; esto consume batería. El usuario debe iniciar y detener la vigilancia desde la aplicación o la notificación.

## Identificadores
- Application ID: `com.codemarket.sacudime`
- Versión: `1.2` (versionCode 3)
- Min SDK: 26
- Compile/Target SDK: 35
