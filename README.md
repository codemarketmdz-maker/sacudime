# Sacudime — CodeMarket

Proyecto Android nativo en Kotlin. Compilación mediante GitHub Actions.

## Compilar APK
1. Descomprimí este ZIP.
2. Subí el contenido de la carpeta `Sacudime` a la raíz de un repositorio GitHub (rama `main`).
3. Abrí **Actions** y ejecutá **Compilar APK Sacudime**.
4. Descargá el artefacto `Sacudime-APK`.

## Configuración
- 1 sacudida: linterna (predeterminada).
- 2 sacudidas: cámara (predeterminada).
- 3 sacudidas: aplicación elegida (predeterminada).
- Se puede cambiar cada acción y seleccionar una aplicación instalada desde la lista.
- Sensibilidad ajustable.
- Servicio en primer plano y notificación persistente.

## Cambios de esta versión
- Conteo de sacudidas corregido: se agrupan los impulsos y se decide la acción al terminar una ventana de 950 ms sin nuevas sacudidas. Ya no se ejecuta prematuramente la acción de una sacudida antes de contar las siguientes.
- Selector de aplicaciones instaladas; ya no hace falta escribir el nombre del paquete.
- Interfaz renovada con el icono de Sacudime, tarjetas, botones y datos de CodeMarket.
- WhatsApp de soporte: 2615117220 (`https://wa.me/5492615117220`).
- Al ejecutar cámara o aplicación, intenta abrirla directamente cuando Android lo permite. Si el sistema bloquea el inicio desde segundo plano, publica una notificación que se debe tocar para abrir el destino.

## Limitaciones reales de Android
Android restringe que un servicio en segundo plano abra actividades arbitrariamente. Por eso no se puede garantizar que cámara u otra app aparezcan automáticamente con la pantalla bloqueada. En esos casos se muestra una notificación de acción; el usuario debe tocarla. La linterna sí puede activarse desde el servicio.

La detección con pantalla apagada depende del sensor, la gestión de batería y las políticas del fabricante. El servicio usa un bloqueo parcial de CPU mientras está activo, con un máximo de cuatro horas por adquisición; esto consume batería. Detené la vigilancia cuando no la necesites.

## Identificadores
- `applicationId`: `com.codemarket.sacudime`
- Versión: `1.1` (versionCode 2)
- Min SDK: 26
