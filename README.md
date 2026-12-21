# 📚 Tu Libro Flow

Lector de libros Android propio de **Brandon Alberto Mendoza Morales (zakponeck)**, estilo lector pro: biblioteca con portadas, temas de lectura, marcadores y voz.

Código original desde cero (Java, sin librerías externas). No copia código ni recursos de Moon+ Reader ni de ninguna otra app; solo toma la idea general de un lector completo.

## Funciones v1.2.0

- **Formatos:** EPUB, PDF, TXT y CBZ, sin conexión. Los libros importados se guardan dentro de la app.
- **Biblioteca:** portadas (EPUB/CBZ/PDF), búsqueda por título/autor, filtros (favoritos, formato, terminados), orden, vista lista/cuadrícula, «Continuar leyendo», progreso por libro y menú largo (favorito, terminado, reiniciar, información, eliminar).
- **Lector de texto (EPUB/TXT):** capítulos con índice ☰, pasar página con ◀ ▶ por pantallas, barra de progreso, texto seleccionable, desplazamiento automático y compartir fragmento.
- **Lector de páginas (PDF/CBZ):** página por página, zoom de pellizco, doble toque para acercar, arrastre, y modo derecha→izquierda para manga.
- **Temas:** Claro naranja, Sepia, Papel, Oscuro, AMOLED, Verde descanso, Azul noche y Dorado.
- **Ajustes Aa:** tamaño de letra, interlineado, márgenes, fuente (serif/sans/mono), mantener pantalla encendida y pantalla completa.
- **Marcadores 🔖:** con nota, por capítulo/página, lista por libro y lista general.
- **Buscar en el libro 🔍:** resultados con fragmento y salto directo (EPUB/TXT).
- **Voz 🔊:** lectura en voz alta del capítulo con la voz del teléfono (TTS), velocidad ajustable.
- **Estadísticas:** libros por formato, favoritos, terminados, marcadores, tiempo de lectura y espacio usado.
- **Respaldo:** exporta/importa progreso, marcadores y ajustes en JSON (no incluye los archivos de los libros).
- **v1.1:** subrayados con colores y notas, diccionario/traducción de la selección, colecciones y etiquetas con filtros, cambiar portada, brillo propio, pasar página con volumen, modo noche automático, tema personalizado, doble página manga en CBZ, importar ZIP con varios libros y formatos FB2/HTML/Markdown, respaldo completo ZIP con libros, exportar subrayados, días/meta de lectura y widget «Continuar leyendo».
- **v1.2:** escaneo automático al iniciar en Download, Documents y carpetas de libros (con acceso a archivos o carpeta elegida), sin duplicar; biblioteca en estanterías bonitas por Seguir leyendo, Favoritos, Recientes y colecciones; vistas Estantería/Cuadrícula/Lista/Compacta, columnas y tamaño de portadas configurables, mostrar/ocultar autor, progreso y formato, y pantalla ⚙ Biblioteca y escaneo.
- Libro de ejemplo incluido para probar sin tener archivos a la mano.
- Abrir EPUB/PDF/TXT/CBZ desde otras apps («Abrir con»).

## Límites honestos

- EPUB con DRM no se puede abrir (ningún lector libre puede).
- PDF escaneado se ve como imagen; la búsqueda y la voz son para EPUB/TXT.
- La voz depende del motor TTS instalado en el teléfono.
- Primera versión: compilada y firmada, pendiente de prueba en el teléfono.

## Compilar

Con Gradle (Android Studio o CI):

```bash
./gradlew assembleDebug
```

Sin Gradle, con JDK 17 + SDK 35 y la llave de firma en variables de entorno:

```bash
export JAVA_HOME=... ANDROID_HOME=...
export TLF_KEYSTORE_FILE=... TLF_KEYSTORE_PASSWORD=... TLF_KEY_ALIAS=tulibroflow TLF_KEY_PASSWORD=...
./build.sh
```

La llave de firma nunca va en el repositorio.

## Licencia

MIT — ver `LICENSE`.
