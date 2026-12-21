# Sacudime 1.3 — CodeMarket

Proyecto Android Kotlin para compilar mediante GitHub Actions.

## Cambios 1.3
- Las acciones se configuran únicamente para 2, 3 o 4 sacudidas. Una sacudida aislada se ignora.
- Ventana de agrupación de movimientos: 1,15 segundos desde el último movimiento.
- Separación mínima entre picos: 320 ms; el acelerómetro debe volver por debajo del umbral antes de contar otro movimiento.
- Monitor en vivo dentro de la app: muestra el conteo 1/4, 2/4, etc. y anima los indicadores al recibir eventos del servicio.
- Sensibilidad por deslizador, con valor inicial intermedio (55).
- La pantalla conserva el diseño azul/amarillo, el logo y los datos de CodeMarket / WhatsApp 2615117220.

## Acciones predeterminadas
- 2 sacudidas: linterna.
- 3 sacudidas: cámara.
- 4 sacudidas: aplicación elegida.
Se pueden cambiar desde la pantalla de configuración.

## Compilar en GitHub
1. Subí el contenido de este ZIP al repositorio.
2. Abrí Actions y ejecutá “Compilar APK Sacudime”.
3. Descargá el artefacto `Sacudime-APK`.

## Nota de compatibilidad
No se ha compilado ni probado en el dispositivo real desde este entorno. En Android 11/MIUI, el inicio de actividades desde un servicio en segundo plano puede estar restringido por el sistema. Esta versión corrige el conteo y añade el monitor; el resultado debe validarse en el Xiaomi.
