# 📚 Tu Libro Flow

Lector de libros Android propio de **Brandon Alberto Mendoza Morales (zakponeck)** — contacto: vargvikernes05@gmail.com — estilo lector pro: biblioteca con portadas, temas de lectura, marcadores y voz. Los créditos también están visibles en la app, en ⚙ Opciones y ajustes y al final de Aa.

Código original desde cero (Java; única librería externa: junrar para RAR, ver `docs/LICENCIAS.md`). No copia código ni recursos de Moon+ Reader ni de ninguna otra app; solo toma la idea general de un lector completo.

## Funciones v1.7.2

- **v1.7.2 (pulido):** WebDAV ya no acepta hosts disfrazados (`127.evil.com`, `192.168.evil.com`) como red local: la IPv4 se valida completa y https exige host real, así usuario/contraseña solo viajan por https o IP local verdadera (incluye enlace local 169.254 y CGNAT 100.64–127). El resumen extractivo ya no corta frases en abreviaturas (Lic., Dr., Dra., Sr., Art., Pág., Cap.…) y el plan para terminar muestra la velocidad acotada (60–600 palabras/min) que realmente usa, sin palabras negativas. Pruebas JVM ampliadas. Sin DRM/AZW3/DjVu (honesto: PDF escaneado sin OCR, MOBI HUFF/CDIC no, PIN oculta no cifra). Créditos zakponeck + vargvikernes05@gmail.com.

## Funciones v1.7.1

- **v1.7.1 (pulido):** compuerta de diálogos en los 57 sitios (una acción por diálogo, siguiente espera al cierre, anti doble toque, guardia de pantalla destruida); lecturas con tope sin truncar en silencio (capítulo EPUB 24 MB, portada 8 MB, TXT 32 MB, DOCX/ODT 24 MB, MOBI 24 MB, OPDS/WebDAV 8 MB, respaldo JSON 16 MB, página CBR con tope durante la extracción, texto PDF 64 MB con aviso); importar respaldo ZIP completo atómico por archivo (.tmp + renombrar, topes 2000 archivos/2 GB total) e importar libros ZIP con tope total 1 GB y borrado del parcial si falla; PIN de privados PBKDF2 con sal (migra el SHA-256 viejo al entrar), bloqueo 30 s tras 5 fallos y texto honesto «oculta, no cifra»; Novedades visibles en Créditos. Sin DRM/AZW3/DjVu. Créditos zakponeck + vargvikernes05@gmail.com.

## Funciones v1.7.0

- **v1.7.0 (herramientas de estudio reales, sin rellenar líneas):** nuevo motor offline `ReadingTools` y botón visible **🧠 Herramientas de estudio** en biblioteca, lector y ⚙ Opciones. Resumen extractivo del capítulo actual con frases reales del libro (compartir o guardar como subrayado categoría Resumen), palabras clave con conteo, tiempo estimado de capítulo/libro según tu velocidad, plan para terminar en X días (palabras, capítulos y min/día), tarjetas de repaso de Mi vocabulario priorizando no vistas/falladas con conteo guardado, y diccionario offline personal pegando líneas `palabra: definición` (búsqueda sin acentos, solo en el teléfono). Pruebas JVM ampliadas. No fingido: no es IA en la nube, no resume PDF escaneado sin texto y no incluye diccionario StarDict/DjVu/OCR. Créditos zakponeck + vargvikernes05@gmail.com.

## Funciones v1.6.0

- **v1.6.0 (auditoría Claude, todo lo viable):** decodificador de entidades HTML extraído a clase propia y corregido en una pasada (`&amp;lt;` ya no se doble-decodifica y los emojis `&#128512;`/`&#x1F600;` salen completos); pruebas JVM automáticas (`tests/CoreTests.java`, 11 pruebas; paso en CI pendiente de pegar en el workflow por scope de GitHub); WebDAV ya no manda usuario/contraseña por `http://` fuera de la red local (https o servidor en casa); lectura rápida **bionic** y **regla de lectura** en Aa; **texto del PDF** básico en el menú del lector (extrae Tj/TJ FlateDecode, buscar con resaltado y copiar; PDF escaneado sin OCR se dice honesto); listas inteligentes ⚡ Sin terminar/Sin empezar/Terminados y filtros por etiqueta 🏷 en biblioteca. No fingido: OCR, diccionario StarDict, DjVu, MOBI HUFF/CDIC y partir MainActivity entero quedan fuera de esta versión (riesgo/tamaño); MANAGE_EXTERNAL_STORAGE se mantiene para escaneo de biblioteca del APK manual. Créditos zakponeck + vargvikernes05@gmail.com.
- **v1.5.0 (Moon+ viable, sin copiar + arquitecturas):** voz TTS con resaltado en el lector de la parte que se está leyendo y desplazamiento a esa línea (interruptor en 🔊 Centro de voz), desplazamiento automático suave por fracción de píxel, espaciado entre párrafos en Aa, y al seleccionar texto aparecen «📖 Diccionario» y «🖍 Subrayar» en el propio menú de selección. Nueva sección **Compatibilidad y arquitecturas** en ⚙ Opciones: detecta Android/API, tipo de equipo (teléfono/tablet/plegable/TV), 32/64 bits y arquitectura del equipo, y explica que el APK es universal **arm64-v8a, armeabi-v7a, x86_64 y x86** desde Android 7, sin código nativo propio y con alineación de página de 16 KB — por eso pesa poco frente a lectores con librerías nativas por arquitectura. Temas, márgenes, interlineado, marcadores con nota, estadísticas, portadas y sincronización WebDAV ya existían y no se duplicaron. Sin DRM/AZW3/DjVu.

## Funciones v1.4.7

- **v1.4.7 (pulido):** portadas, páginas de cómic (incluida la segunda en doble página, con su propio muestreo) e imágenes EPUB con techo de alto al decodificar, para que una imagen altísima no agote la memoria; importar/escanear que termina tras cerrar ya no muestra avisos ni diálogos sobre la pantalla cerrada. Créditos de zakponeck (vargvikernes05@gmail.com) en Ajustes.

## Funciones v1.4.6

- **Formatos:** EPUB, PDF, TXT, CBZ, CBR/RAR5, DOCX, ODT, RTF, MOBI (sin DRM), FB2, HTML y Markdown, sin conexión. Los libros importados se guardan dentro de la app.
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
- **v1.3 (estilo Moon+ v11 + ReadEra/Moon viable y gratis):** interfaz Material 3 expresiva (botones píldora, tarjetas redondeadas, ripple), modo E-Ink blanco y negro con portadas en gris, centro de voz TTS con MediaSession (pausa/reanudar/saltar desde notificación o centro multimedia, voz, tono, temporizador para dormir y siguiente capítulo automático), widget horizontal con portada que se refresca y barra de progreso, cómics CBR/RAR5 con junrar, EPUB con texto centrado/encabezados/imágenes a tamaño correcto y capítulos grandes sin renderizar a medias, posición conservada al rotar o desplegar (plegables), tocar lados para pasar página y centro para barras, modo enfoque, alineación, guiones, fuente TTF/OTF importada, filtro cálido, invertir/recortar PDF y cómics, editar título/autor/serie, estanterías por autor y serie, buscar en todos los libros, detectar duplicados, catálogos OPDS gratuitos y sincronización de respaldo por WebDAV.
- **v1.4 (más Pro y personalización, gratis):** perfiles de lectura de un toque (Novela, Estudio jurídico, Noche suave, Letra grande, E-Ink, Manga/cómic, Día claro), ajustes solo para cada libro (tema, letra, fondo, brillo, PDF/cómic) con restablecer, tipografía avanzada (espaciado entre letras, negrita, intensidad del texto), fondos del lector (liso, papel rayado, puntos, degradado, viñeta), color de acento, tarjetas rectas/suaves/muy redondeadas y estilo de estantería, zonas táctiles configurables (izquierda/centro/derecha), animación al pasar página (deslizar/fundido/zoom), barra de estado con reloj/batería/sesión/tiempo restante, recordatorio de descanso visual, calificación con estrellas y estado de lectura (Quiero leer/Leyendo/Pausado/Terminado) con filtros, libros privados ocultos con PIN local, vocabulario personal desde el diccionario, subrayados por color/estilo/categoría con búsqueda y exportación texto/Markdown/HTML, pronunciaciones personalizadas para TTS, estadísticas con racha/promedio/mejor día/calificación media y exportar/importar tu personalización.
- **v1.4.1 (pulido):** guardado atómico con copia `.bak` y recuperación si un JSON se daña (el dañado se conserva), listas seguras entre hilos (escanear/importar ya no puede cerrar la biblioteca), caché de portadas y búsqueda con espera para desplazar fluido, fila de acciones deslizable para que «⚙ Opciones» nunca quede cortado, descripciones accesibles en botones de ícono y libros, títulos con «…», privados fuera de los conteos visibles, botón para limpiar búsqueda/filtro, voz TTS perezosa (solo arranca al usarla), pantalla encendida solo en el lector, nada gastando batería en segundo plano, guardado del lector con espera al pasar páginas, doble toque al abrir protegido y errores claros si un libro no tiene páginas/capítulos legibles.
- **v1.4.2 (pulido):** diálogos y menús siguen el tema claro/oscuro/E-Ink (sin pantallas negras del sistema), botones de diálogo/campos/checks/seekbars de 48-52 dp, textos con mejor interlineado y títulos largos en dos líneas, portadas decodificadas en segundo plano con máximo 4 hilos y marcador legible, búsqueda sin acentos y por serie, cuadrícula con más columnas en horizontal y título del lector en dos líneas. Sin DRM/AZW3/DjVu.
- **v1.4.3 (pulido):** contraste correcto de barras de estado/navegación en temas claros, oscuros y E-Ink; diálogos E-Ink sin animación y botones de diálogo con texto en dos líneas; objetivos táctiles de 52 dp en menú, volver, favorito, anterior/siguiente y herramientas del lector; títulos/subtítulos/autores/etiquetas de progreso en dos líneas; insets con teclado, rotación/plegable con un solo redibujo conservando posición del lector y desplazamiento de biblioteca, E-Ink sin rebote ni desplazamiento suave, búsqueda con acción Buscar y filtros accesibles.
- **v1.4.6 (pulido):** el guardado de biblioteca/marcadores/subrayados y el widget ya no escriben en el hilo principal (se coalescen y se vacían en síncrono al pausar/cerrar, sin perder datos); el escaneo automático ya no redibuja la biblioteca al arrancar ni al terminar sin libros nuevos; la búsqueda reutiliza el texto sin acentos en caché por libro; las estanterías por colección/autor/serie se agrupan en una sola pasada; filas de diálogos y menús con táctil mínimo de 48dp. Créditos de zakponeck (vargvikernes05@gmail.com) en Ajustes.
- **v1.4.5 (pulido):** al cerrar la app se cancelan todas las tareas pendientes (escaneo, búsqueda, guardado, temporizador de voz y redibujos) para que nada se dispare sobre una pantalla cerrada; los avisos ya no se encolan (uno nuevo reemplaza al anterior) y el dex se compila en modo release, más ligero. Créditos de zakponeck (vargvikernes05@gmail.com) visibles en Ajustes.
- **v1.4.4 (universal y optimización):** un solo APK sin código nativo (ARM/x86, 32/64 bits, alineación de página de 16 KB) desde **Android 7 (API 24)**; teléfono, tablet, plegable, **Android TV/Google TV** (banner, lanzador Leanback, foco visible con control, flechas/RePág/AvPág para pasar página, margen de overscan) y E-Ink. Cuadrícula según ancho real (hasta 10 columnas en TV) y columna de lectura centrada en pantallas anchas. Rendimiento/batería: biblioteca paginada de 48 en 48 con «Mostrar más», estanterías de 12, portadas a tamaño justo con 2 hilos y descarte de listas viejas, caché de páginas PDF/cómic y de capítulo EPUB, render de página según pantalla con techo de memoria, guardado sin reescribir si nada cambió, TTS sin reaplicar ajustes ni recompilar pronunciaciones por parte y liberación de cachés cuando el sistema pide memoria. Corregido un cierre en Android 8-9 al abrir lector/Ajustes (`ProgressBar.setMinWidth` es API 29). Créditos de zakponeck con correo en Ajustes.
- Libro de ejemplo incluido para probar sin tener archivos a la mano.
- Abrir EPUB/PDF/TXT/CBZ desde otras apps («Abrir con»).

## Límites honestos

- EPUB/MOBI con DRM no se puede abrir (ningún lector libre puede). AZW3/KF8, DjVu y DOC antiguo no están soportados; MOBI con compresión HUFF/CDIC tampoco.
- En Android 7 (API 24-25) todo funciona excepto CBR/RAR, porque junrar usa `java.nio.file`/`Instant` (API 26); CBR pide Android 8 o superior. En TV la importación por selector de archivos depende del equipo; el escaneo y abrir libros ya importados funcionan con el control.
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
