# DoDeReBu_App v5.0

────────────────────────────────────────────────────────────────────────────────
CATALÀ
────────────────────────────────────────────────────────────────────────────────

Editor de partitures i aplicació d'entrenament auditiu (*ear training*), basat en
una solmització de dotze sons (Do De Re Ri Mi Fa Fo So Sa La Li Ti). Els noms poden
ser fixos (cada nom és sempre el mateix so; és l'opció per defecte) o de do mòbil
(la tònica es diu sempre do): es tria amb el botó Absolut / Mòbil.

## Funcionalitats

- Editor de graella de notes amb entrada per ratolí (afegir, allargar, esborrar,
  moure, dividir), desfer/refer complet i selecció/còpia/enganxament de patrons.
- Lectura i escriptura de fitxers MIDI, amb marques de tempo, tonalitat, compàs i
  volum integrades a la partitura.
- Lectura i escriptura de MusicXML comprimit (`.mxl`), compatible amb MuseScore:
  tracks, acords com a símbols, lletra amb estrofes i repeticions.
- Marques de repetició (caselles, D.C., D.S., coda, Fine) que la reproducció
  segueix, amb un detector automàtic de repeticions, i títols de les parts
  (Intro, A, Pont…).
- Línia d'acords i línia de lletra sincronitzades amb la graella.
- Exportació a PDF i SVG ("dodecagrames").
- Més de vuitanta exercicis d'entrenament auditiu (DoDeReBu, entrenament general
  i jazz): reconeixement d'intervals, dictat melòdic, progressions diatòniques,
  arpegis, blues de dotze compassos, etc.
- Interfície en català, anglès i castellà (`resources/i18n`).

## Requisits

- Java 16 (JDK)
- Maven

## Compilació i execució

El projecte es gestiona amb Maven (`pom.xml`); no té cap plugin de shade/assembly,
així que la manera més senzilla de compilar i executar-lo és obrint el projecte amb
un IDE compatible amb Maven (p.ex. NetBeans o IntelliJ), que resol les dependències
(`jmusic`, `batik`, `pdfbox`) automàticament, i executant la classe principal
`dodecagraphone.ui.MyMain`.

Per compilar des de la línia d'ordres: `mvn package` genera el `.jar` a `target/`,
però cal afegir les dependències declarades al `pom.xml` al classpath per executar-lo
(p.ex. amb `mvn dependency:build-classpath`). Els scripts per generar un executable
portable amb JRE integrat són eines de build internes, no incloses en aquest
repositori.

## Llicència

Aquest programari es distribueix sota la **PolyForm Noncommercial License 1.0.0**:
lliure per a qualsevol ús no comercial (incloent-hi modificació i redistribució),
però no es pot utilitzar per prestar serveis de pagament ni vendre'l sense una
llicència comercial separada. Vegeu [LICENSE.txt](LICENSE.txt) per al text complet
(anglès i traducció orientativa al català).

## Contacte

Hi ha dues vies, i totes dues van bé:

- **[Issues de GitHub](https://github.com/Reugilos/DoDeReBu/issues)** — per a errors i
  suggeriments. Són públiques, o sigui que el que s'hi respon serveix a tothom.
- **doderebuapp@dodecaphenia.org** — per a consultes, o si prefereixes no obrir-hi un compte.

────────────────────────────────────────────────────────────────────────────────
ENGLISH
────────────────────────────────────────────────────────────────────────────────

Score editor and ear-training application, based on twelve-tone solmization
(Do De Re Ri Mi Fa Fo So Sa La Li Ti). Note names can be fixed (each name is always
the same pitch; the default) or movable do (the tonic is always called do): switch
between them with the Absolut / Mobile button.

## Features

- Note-grid editor with mouse input (add, extend, delete, move, split notes),
  full undo/redo, and pattern selection/copy/paste.
- MIDI file reading and writing, with tempo, key, time-signature, and volume
  marks embedded in the score.
- Compressed MusicXML (`.mxl`) reading and writing, compatible with MuseScore:
  tracks, chords as symbols, lyrics with verses, and repeats.
- Repeat marks (endings, D.C., D.S., coda, Fine) followed by playback, with an
  automatic repeat detector, and section titles (Intro, A, Bridge…).
- Chord-symbol line and lyrics line synchronized with the grid.
- PDF and SVG export ("dodecagrams").
- Over eighty ear-training exercises (DoDeReBu, general ear training, and jazz):
  interval recognition, melodic dictation, diatonic progressions, arpeggios,
  twelve-bar blues, and more.
- Catalan, English and Spanish UI (`resources/i18n`).

## Requirements

- Java 16 (JDK)
- Maven

## Build & run

The project is managed with Maven (`pom.xml`); it has no shade/assembly plugin,
so the simplest way to build and run it is to open the project in a
Maven-aware IDE (e.g. NetBeans or IntelliJ), which resolves the dependencies
(`jmusic`, `batik`, `pdfbox`) automatically, and run the main class
`dodecagraphone.ui.MyMain`.

To build from the command line: `mvn package` produces the `.jar` in `target/`,
but you need to add the dependencies declared in `pom.xml` to the classpath to
run it (e.g. with `mvn dependency:build-classpath`). The scripts that generate
a portable executable with an embedded JRE are internal build tools, not
included in this repository.

## License

This software is distributed under the **PolyForm Noncommercial License 1.0.0**:
free for any noncommercial use (including modification and redistribution), but
it may not be used to provide paid services or be sold without a separate
commercial license. See [LICENSE.txt](LICENSE.txt) for the full text (English
and an orientative Catalan translation).

## Contact

Either way works:

- **[GitHub Issues](https://github.com/Reugilos/DoDeReBu/issues)** — for bugs and
  suggestions. They are public, so an answer there helps everyone.
- **doderebuapp@dodecaphenia.org** — for questions, or if you would rather not open an
  account there.

────────────────────────────────────────────────────────────────────────────────
CASTELLANO
────────────────────────────────────────────────────────────────────────────────

Editor de partituras y aplicación de entrenamiento auditivo (*ear training*),
basado en una solmización de doce sonidos (Do De Re Ri Mi Fa Fo So Sa La Li Ti).
Los nombres pueden ser fijos (cada nombre es siempre el mismo sonido; es la opción
por defecto) o de do móvil (la tónica se llama siempre do): se elige con el botón
Absoluto / Móvil.

## Funcionalidades

- Editor de cuadrícula de notas con entrada por ratón (añadir, alargar, borrar,
  mover, dividir), deshacer/rehacer completo y selección/copia/pegado de patrones.
- Lectura y escritura de archivos MIDI, con marcas de tempo, tonalidad, compás y
  volumen integradas en la partitura.
- Lectura y escritura de MusicXML comprimido (`.mxl`), compatible con MuseScore:
  pistas, acordes como símbolos, letra con estrofas y repeticiones.
- Marcas de repetición (casillas, D.C., D.S., coda, Fine) que la reproducción
  sigue, con un detector automático de repeticiones, y títulos de las partes
  (Intro, A, Puente…).
- Línea de acordes y línea de letra sincronizadas con la cuadrícula.
- Exportación a PDF y SVG ("dodecagramas").
- Más de ochenta ejercicios de entrenamiento auditivo (DoDeReBu, entrenamiento
  general y jazz): reconocimiento de intervalos, dictado melódico, progresiones
  diatónicas, arpegios, blues de doce compases, etc.
- Interfaz en catalán, inglés y castellano (`resources/i18n`).

## Requisitos

- Java 16 (JDK)
- Maven

## Compilación y ejecución

El proyecto se gestiona con Maven (`pom.xml`); no tiene ningún plugin de
shade/assembly, así que la manera más sencilla de compilarlo y ejecutarlo es abrir
el proyecto con un IDE compatible con Maven (p. ej. NetBeans o IntelliJ), que
resuelve las dependencias (`jmusic`, `batik`, `pdfbox`) automáticamente, y ejecutar
la clase principal `dodecagraphone.ui.MyMain`.

Para compilar desde la línea de comandos: `mvn package` genera el `.jar` en
`target/`, pero hay que añadir al classpath las dependencias declaradas en el
`pom.xml` para ejecutarlo (p. ej. con `mvn dependency:build-classpath`). Los scripts
para generar un ejecutable portable con JRE integrado son herramientas de build
internas, no incluidas en este repositorio.

## Licencia

Este software se distribuye bajo la **PolyForm Noncommercial License 1.0.0**:
libre para cualquier uso no comercial (incluidas la modificación y la
redistribución), pero no se puede utilizar para prestar servicios de pago ni
venderlo sin una licencia comercial aparte. Véase [LICENSE.txt](LICENSE.txt) para
el texto completo (en inglés, con una traducción orientativa al catalán).

## Contacto

Hay dos vías, y las dos van bien:

- **[Issues de GitHub](https://github.com/Reugilos/DoDeReBu/issues)** — para errores
  y sugerencias. Son públicas, o sea que lo que se responde allí sirve a todo el mundo.
- **doderebuapp@dodecaphenia.org** — para consultas, o si prefieres no abrir una cuenta allí.
