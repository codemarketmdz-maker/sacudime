# Sacudime — CodeMarket

Proyecto Android nativo en Kotlin. Se compila desde GitHub Actions.

## Compilar
1. Subí el contenido de este ZIP a un repositorio GitHub.
2. Usá la rama `main` (o `master`).
3. Abrí **Actions** y ejecutá **Compilar APK Sacudime**.
4. Descargá el artefacto `Sacudime-APK`.

## Funciones incluidas
- Detección de 1, 2 y 3 sacudidas.
- Acción configurable por cantidad: linterna, cámara, app indicada o ninguna.
- Sensibilidad ajustable.
- Servicio en primer plano con notificación persistente.
- Control de linterna desde el servicio.

## Importante sobre Android
- Para iniciar la vigilancia, el usuario debe abrir la app y tocar Activar.
- Android puede limitar sensores y servicios en segundo plano según fabricante, versión, ahorro de batería y permisos. La detección con pantalla apagada debe probarse en cada teléfono.
- Se usa un bloqueo parcial de CPU de hasta 8 horas mientras la vigilancia está activa; consume batería. Detené la vigilancia cuando no la necesites.
- Por las restricciones de Android, abrir cámara u otra app directamente desde segundo plano no está garantizado. En esos casos Sacudime publica una notificación que el usuario toca para abrirla.
- Para abrir otra app, ingresá su nombre de paquete (por ejemplo `com.whatsapp`). La disponibilidad depende de que esté instalada y permita un intent de inicio.
- El uso de `specialUse` como tipo de servicio en primer plano puede requerir declaración y revisión específica si se publica en Google Play.

## Identificadores
- Aplicación: `com.codemarket.sacudime`
- Versión: `1.0`
- Min SDK: 26
