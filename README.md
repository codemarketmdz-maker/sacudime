# Sacudime 1.5

Proyecto Android para compilar mediante GitHub Actions.

## Compilación
1. Subí el contenido de esta carpeta al repositorio `codemarketmdz-maker/sacudime`, reemplazando los archivos del proyecto.
2. Abrí **Actions**.
3. Ejecutá **Compilar APK Sacudime 1.5** o esperá la compilación automática.
4. Descargá el artefacto **Sacudime-APK-1.5**.

## Actualización
Se conserva `applicationId = com.codemarket.sacudime` y se incrementa `versionCode` a 5 para instalar sobre una versión anterior compatible, sin desinstalarla. Si Android informa que la firma no coincide, no desinstales la versión actual antes de revisar la clave de firma.

## Permisos y límites
- No utiliza accesibilidad.
- No solicita permiso CAMERA porque abre la aplicación de cámara del sistema.
- El botón de batería abre el diálogo oficial de Android para solicitar la excepción; el usuario debe aceptarla.
- El botón de inicio automático intenta abrir el ajuste de Xiaomi/MIUI. Si no está disponible, muestra los ajustes de la aplicación y la ruta manual.
- Android y MIUI pueden restringir el inicio de actividades desde segundo plano. La excepción de batería y el inicio automático ayudan, pero no garantizan que cámara u otras apps se abran con pantalla bloqueada.
- Nunca se salta PIN, patrón ni huella.

## Nota
El monitor muestra la secuencia detectada. Probá sensibilidad y comportamiento en el teléfono real; los sensores y las políticas de cada fabricante varían.
