/*
 * PolyForm Noncommercial License 1.0.0
 * Copyright (c) 2024-2026 Pau Bofill. Powered by Claude AI.
 * Full license / Llicència completa: LICENSE (project root / arrel del projecte)
 */
package dodecagraphone.model.component;

import dodecagraphone.MyController;
import dodecagraphone.model.MyChoice;
import dodecagraphone.model.RepeatMarks;
import dodecagraphone.model.ToneRange;
import dodecagraphone.model.sound.BackgroundChordPlayer;
import dodecagraphone.model.chord.Chord;
import dodecagraphone.model.component.MyGridSquare.SubSquare;
import dodecagraphone.model.mixer.MyTrack;
import dodecagraphone.model.sound.SampleOrMidi;
import dodecagraphone.model.sound.SoundWithMidi;
import dodecagraphone.ui.I18n;
import dodecagraphone.ui.DrawKit;
import dodecagraphone.ui.Settings;
import dodecagraphone.ui.Utilities;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.sound.midi.MidiMessage;

/**
 * [CA] Graella de notes de la partitura: un array de {@link MyGridSquare} on
 * les files corresponen a valors MIDI (notes) i les columnes a instants de
 * temps. Cada cel·la pot estar activada o desactivada (polifònica: diverses
 * notes per cel·la). Gestiona el rendering offscreen (
 * {@code drawFullGridinOffscreen} i {@code drawCurrentCamInOffscreen}),
 * el {@code changeMap} de paràmetres globals, la reproducció MIDI de notes i
 * acords de fons, i la detecció de columna d'edició via {@code getEditingCol}.
 * <p>
 * [EN] Score note grid: an array of {@link MyGridSquare} where rows correspond
 * to MIDI values (notes) and columns to time instants. Each cell can be on or
 * off (polyphonic: multiple notes per cell). Manages offscreen rendering
 * ({@code drawFullGridinOffscreen} and {@code drawCurrentCamInOffscreen}),
 * the global-parameter {@code changeMap}, MIDI note and background chord
 * playback, and editing column detection via {@code getEditingCol}.
 *
 * @author Pau Bofill
 * @author Claude IA
 * @version 5.0
 */
public class MyGridScore extends MyComponent {

    /**
     * Player of the background chords.
     */
    protected BackgroundChordPlayer background;
    /**
     * The array of grid squares.
     */
    protected MyGridSquare[][] grid;
    /**
     * If whichRow equals -1, whichCol should also be -1 (see whichCol() and
     * whichRow().
     */
    private int whichRow = -1;
    private int whichCol = -1;
    protected MyCamera cam;
    // protected MyXiloKeyboard keyboard;
    protected int numBeatsMeasure;
    /**
     * 4 = quarter note.
     */
    protected int beatFigure;
    /**
     * Valors de base (col 0) per a computeBeatMeasureLines.
     * No es modifiquen per applyChangesAt; reflecteixen l'estat inicial de la partitura.
     */
    private int baseNColsBeat    = 0;
    private int baseNBeatsMeasure = 0;
    private int baseBeatFigure    = 0; // 0 = no inicialitzat
    /** Nombre de columnes per pàgina, calculat una sola vegada a freezeBaseTimingParams(). */
    private int fixedColsPerPage  = 0;
    /** Mida del buffer offscreen en columnes. 0 = usa nCols (mida màxima). */
    private int nColsBuffer = 0;
    protected String label = "";
    protected String title = "";
    protected String author = "";
    protected String description = "";
    protected int nKeys;
    /** Files de buffer (2 octaves) per sobre i per sota del rang visible. */
    protected static final int BUFFER = 24;

    /**
     * The midi note of the current key.
     */
    protected int midiKey;
    /**
     * The mode of the current key (M-ajor, m-inor, A-tonal).
     */
    protected char scaleMode;
    /**
     * The notes selected in choice are gray.Values relative to key.
     */
    protected volatile MyChoice choice;
    /**
     * When deciding which strips to highlight, it commutes from pentagrama
     * strips to choice strips.
     */
    protected volatile boolean usePentagramaStrips;
    /**
     * When set, the keyboard is displayed to the left of the screen.
     */
    protected boolean useScreenKeyboardRight;
    /** [CA] Mostra el nom absolut/mòbil de la nota. / [EN] Shows the note's absolute/mobile name. */
    public static final int NOTE_DISPLAY_NAMES = 0;
    /** [CA] Mostra l'interval en semitons (0..11) relatiu a la tonalitat. / [EN] Shows the interval in semitones (0..11) relative to the key. */
    public static final int NOTE_DISPLAY_INTERV = 1;
    /** [CA] Mostra el grau diatònic (1..7, amb alteració) relatiu a la tonalitat. / [EN] Shows the diatonic degree (1..7, with alteration) relative to the key. */
    public static final int NOTE_DISPLAY_DEGREE = 2;
    /** [CA] Mostra el nom anglosaxó absolut de la nota (p.ex. "Eb"). / [EN] Shows the note's absolute Anglo-Saxon name (e.g. "Eb"). */
    public static final int NOTE_DISPLAY_ANGLO = 3;
    /** [CA] No mostra res sobre la nota (només el tick de nota audible). / [EN] Shows nothing on the note (only the audible-note tick). */
    public static final int NOTE_DISPLAY_HIDE = 4;

    /**
     * When set, indicates what is written in each note's square: its name,
     * its interval, diatonic degree or Anglo-Saxon name relative to the key
     * (or absolute, for the Anglo-Saxon name), or nothing (hidden).
     */
    protected int noteDisplayMode;
    /**
     * When set, the anacrusis is fitted to fill the first page.
     */
    protected boolean fitAnacrusis;
    /**
     * [CA] Factor d'escala horitzontal aplicat per {@code drawCurrentCam()} (mode
     * impressió/exportació) quan fit-anacrusis comprimeix un compàs extra a la
     * primera pàgina. {@code 1.0} quan no s'aplica compressió.
     * <p>
     * [EN] Horizontal scale factor applied by {@code drawCurrentCam()} (print/export
     * mode) when fit-anacrusis compresses an extra measure into the first page.
     * {@code 1.0} when no compression applies.
     */
    private double printFitScaleX = 1.0;
    /**
     * [CA] Cert si {@code drawCurrentCam()} està aplicant la compressió fit-anacrusis
     * actual (usat per {@code drawSquare}/{@code drawBeatLine}/{@code drawMeasureLine}
     * en mode impressió).
     * <p>
     * [EN] True while {@code drawCurrentCam()} is applying fit-anacrusis compression
     * (used by {@code drawSquare}/{@code drawBeatLine}/{@code drawMeasureLine} in
     * print mode).
     */
    private boolean printFitActive = false;
    /**
     * [CA] Origen (x1) i offset de columna font (x2) usats per {@link #getPrintScreenX(int)},
     * en les mateixes unitats i amb el mateix floor/round que el bloc de línies de
     * beat/compàs en screen-space de {@link #draw(java.awt.Graphics2D)} i de
     * {@code MyChordSymbolLine}/{@code MyLyrics}, perquè les tres franges quedin
     * alineades píxel a píxel.
     * <p>
     * [EN] Origin (x1) and source column offset (x2) used by {@link #getPrintScreenX(int)},
     * in the same units and with the same floor/round as the screen-space beat/measure
     * line block in {@link #draw(java.awt.Graphics2D)} and in
     * {@code MyChordSymbolLine}/{@code MyLyrics}, so the three strips stay pixel-aligned.
     */
    private int printFitX1 = 0;
    private int printFitX2 = 0;
    /**
     * Whwen set, note names are written in Mobile Do
     */
    protected boolean useMobileDo;
    /**
     * PlayBar is delayed by this amount (in colums)
     */
    protected int delay;
    
    protected boolean gridColorsHaveChanged;

    /**
     * Chord vs score column, to be displayed in MyChordSymbolLine.
     */
    protected Map<Integer, Chord> chordSymbolLine;
    /**
     * Chord vs score column, to be played with the background player. If the
     * root = -2, stop the current chord.
     */
    protected Map<Integer, Chord> backgroundChordLine;
    /**
     * Text message vs score column, to be displayed in MyStatusBar.
     */
    protected Map<Integer, String> messages;
    /**
     * Midi message vs score column, to be run by the midi player (see the
     * SoundWithMidi class).
     */
    protected Map<Integer, ArrayList<MidiMessage>> midiMessages;
    /**
     * Mapa de canvis de paràmetres indexat per columna de partitura.
     * Cada entrada registra quins paràmetres canvien en arribar a aquella columna.
     */
    private final TreeMap<Integer, ScoreChange> changeMap = new TreeMap<>();

    /**
     * Representa un conjunt de canvis de paràmetres globals en una columna concreta.
     * Els camps null signifiquen "sense canvi" per a aquell paràmetre.
     */
    public static class ScoreChange {
        public Integer tempo;
        public Integer midiKey;
        public Character scaleMode;
        public Integer nBeatsMeasure;
        /** Figura del beat (4 = negra, 8 = corxera, etc.). */
        public Integer beatFigure;
        /** Nombre de columnes per quarter note (paràmetre independent de l'amplada del beat). */
        public Integer nColsQuarter;
        /** Nombre de columnes per beat (calculat a partir de nColsQuarter i beatFigure). */
        public Integer nColsBeat;
        public Integer nMeasuresCam;
        /**
         * Fase del comptador de beat en arribar a aquesta columna (null = reinicia a 0).
         * Usada per fixar les posicions de les barres de compàs després d'inserir columnes.
         */
        public Integer measurePhase;
        /** Fase del comptador de col-dins-beat en arribar a aquesta columna (null = reinicia a 0). */
        public Integer colInBeatPhase;
        public final Map<Integer, Integer> trackVelocities = new HashMap<>();
        /** Instrument (programa GM) per pista a partir d'aquesta columna. / Instrument (GM program) per track from this column on. */
        public final Map<Integer, Integer> trackInstruments = new HashMap<>();
        /** Marques de repetició d'aquesta columna ({@link dodecagraphone.model.RepeatMarks}). No canvien
         *  res en reproduir: la música ja és desplegada. / Repeat marks; no effect on playback. */
        public final java.util.TreeSet<String> repeats = dodecagraphone.model.RepeatMarks.newSet();
        /** [CA] Títol de la part que comença en aquesta columna (Intro, A, pont…), o null. És d'una
         *  columna, com les repeticions. / [EN] Title of the section starting here, or null. */
        public String part;

        /**
         * [CA] L'entrada en el format de persistència ({@code CHANGEMAP:col=…::tempo=…}).
         * [EN] The entry in its persistence format.
         */
        public String toMeta(int col) {
            StringBuilder sb = new StringBuilder("CHANGEMAP:col=").append(col);
            if (tempo != null)          sb.append("::tempo=").append(tempo);
            if (midiKey != null)        sb.append("::midiKey=").append(midiKey);
            if (scaleMode != null)      sb.append("::scaleMode=").append(scaleMode);
            if (nBeatsMeasure != null)  sb.append("::nBeatsMeasure=").append(nBeatsMeasure);
            if (beatFigure != null)     sb.append("::beatFigure=").append(beatFigure);
            if (nColsQuarter != null)   sb.append("::nColsQuarter=").append(nColsQuarter);
            if (nMeasuresCam != null)   sb.append("::nMeasuresCam=").append(nMeasuresCam);
            if (measurePhase != null)   sb.append("::measurePhase=").append(measurePhase);
            if (colInBeatPhase != null) sb.append("::colInBeatPhase=").append(colInBeatPhase);
            for (Map.Entry<Integer, Integer> e : trackVelocities.entrySet())
                sb.append("::vel:").append(e.getKey()).append("=").append(e.getValue());
            for (Map.Entry<Integer, Integer> e : trackInstruments.entrySet())
                sb.append("::instr:").append(e.getKey()).append("=").append(e.getValue());
            if (!repeats.isEmpty())
                sb.append("::rep=").append(dodecagraphone.model.RepeatMarks.format(repeats));
            if (part != null) sb.append("::part=").append(part);
            return sb.toString();
        }

        /**
         * [CA] Llegeix un text {@code CHANGEMAP:} i omple aquesta entrada.
         * [EN] Fills this entry from a {@code CHANGEMAP:} text.
         *
         * @return [CA] la columna, o -1 si no n'hi ha / [EN] the column, or -1
         */
        public int readMeta(String text) {
            int col = -1;
            for (String p : text.substring(10).split("::")) {
                int eq = p.indexOf('=');
                if (eq < 0) continue;
                String k = p.substring(0, eq), v = p.substring(eq + 1);
                if (k.equals("scaleMode")) { scaleMode = v.charAt(0); continue; }
                if (k.equals("rep")) { repeats.addAll(dodecagraphone.model.RepeatMarks.parse(v)); continue; }
                if (k.equals("part")) { part = netejaPart(v); continue; }
                int n;
                try { n = Integer.parseInt(v.trim()); } catch (NumberFormatException e) { continue; }
                switch (k) {
                    case "col": col = n; break;
                    case "tempo": tempo = n; break;
                    case "midiKey": midiKey = n; break;
                    case "nBeatsMeasure": nBeatsMeasure = n; break;
                    case "beatFigure": beatFigure = n; break;
                    case "nColsQuarter": nColsQuarter = n; break;
                    case "nMeasuresCam": nMeasuresCam = n; break;
                    case "measurePhase": measurePhase = n; break;
                    case "colInBeatPhase": colInBeatPhase = n; break;
                    default:
                        if (k.startsWith("vel:")) trackVelocities.put(Integer.parseInt(k.substring(4)), n);
                        else if (k.startsWith("instr:")) trackInstruments.put(Integer.parseInt(k.substring(6)), n);
                }
            }
            return col;
        }

        /**
         * [CA] Deixa un títol de part a punt de desar: sense espais de més ni el separador
         * {@code ::} del format; {@code null} si no en queda res.
         * [EN] Cleans a section title for storage; {@code null} when empty.
         */
        public static String netejaPart(String t) {
            t = t == null ? "" : t.replaceAll("\\s+", " ").replaceAll("::+", ":").trim();
            return t.isEmpty() ? null : t;
        }

        /**
         * Aplica els camps no-null de {@code other} sobre aquest objecte.
         *
         * @param other el ScoreChange a fusionar
         */
        public void mergeFrom(ScoreChange other) {
            if (other.tempo != null)         this.tempo = other.tempo;
            if (other.midiKey != null)       this.midiKey = other.midiKey;
            if (other.scaleMode != null)     this.scaleMode = other.scaleMode;
            if (other.nBeatsMeasure != null) this.nBeatsMeasure = other.nBeatsMeasure;
            if (other.beatFigure != null)    this.beatFigure = other.beatFigure;
            if (other.nColsQuarter != null)  this.nColsQuarter = other.nColsQuarter;
            if (other.nColsBeat != null)     this.nColsBeat = other.nColsBeat;
            if (other.nMeasuresCam != null)  this.nMeasuresCam = other.nMeasuresCam;
            if (other.measurePhase != null)  this.measurePhase = other.measurePhase;
            if (other.colInBeatPhase != null) this.colInBeatPhase = other.colInBeatPhase;
            this.trackVelocities.putAll(other.trackVelocities);
            this.trackInstruments.putAll(other.trackInstruments);
            this.repeats.addAll(other.repeats);
            if (other.part != null) this.part = other.part;
        }

        /**
         * Retorna una còpia independent d'aquest ScoreChange (inclòs el mapa
         * {@code trackVelocities}). Útil per desar l'estat en un event d'undo.
         *
         * @return còpia profunda
         */
        public ScoreChange copy() {
            ScoreChange c = new ScoreChange();
            c.mergeFrom(this);
            return c;
        }

        /**
         * [CA] Compara aquesta entrada amb una altra camp a camp. Un
         * {@code other} null equival a una entrada buida.
         * <p>
         * [EN] Compares this entry with another field by field. A null
         * {@code other} is equivalent to an empty entry.
         *
         * @param other [CA] entrada a comparar / [EN] entry to compare with
         * @return [CA] cert si totes dues tenen els mateixos valors / [EN] true if both hold the same values
         */
        public boolean sameAs(ScoreChange other) {
            if (other == null) return isEmpty();
            return java.util.Objects.equals(tempo, other.tempo)
                    && java.util.Objects.equals(midiKey, other.midiKey)
                    && java.util.Objects.equals(scaleMode, other.scaleMode)
                    && java.util.Objects.equals(nBeatsMeasure, other.nBeatsMeasure)
                    && java.util.Objects.equals(beatFigure, other.beatFigure)
                    && java.util.Objects.equals(nColsQuarter, other.nColsQuarter)
                    && java.util.Objects.equals(nColsBeat, other.nColsBeat)
                    && java.util.Objects.equals(nMeasuresCam, other.nMeasuresCam)
                    && java.util.Objects.equals(measurePhase, other.measurePhase)
                    && java.util.Objects.equals(colInBeatPhase, other.colInBeatPhase)
                    && trackVelocities.equals(other.trackVelocities)
                    && trackInstruments.equals(other.trackInstruments)
                    && repeats.equals(other.repeats)
                    && java.util.Objects.equals(part, other.part);
        }

        /**
         * @return cert si no hi ha cap camp establert (tots null i sense velocitats)
         */
        public boolean isEmpty() {
            return tempo == null && midiKey == null && scaleMode == null
                    && nBeatsMeasure == null && beatFigure == null
                    && nColsQuarter == null && nColsBeat == null
                    && nMeasuresCam == null && measurePhase == null
                    && colInBeatPhase == null && trackVelocities.isEmpty()
                    && trackInstruments.isEmpty() && repeats.isEmpty() && part == null;
        }
    }

    /**
     * The first column of the score to the right of the camera. When 0, the
     * score is just out of sight.
     */
    protected volatile int currentCol;

    protected MyXiloKeyboard keyboard;

    /**
     * [CA] Inicialitza tots els atributs i crea la graella amb totes les
     * cel·les a null (sense nota). Congela els paràmetres de timing base
     * ({@code freezeBaseTimingParams}) i estableix la posició inicial de la
     * càmera.
     * <p>
     * [EN] Initialises all attributes and creates the grid with all cells set
     * to null (no note). Freezes the base timing parameters
     * ({@code freezeBaseTimingParams}) and sets the initial camera position.
     *
     * @param firstCol [CA] primera columna del component / [EN] first column of the component
     * @param firstRow [CA] primera fila del component / [EN] first row of the component
     * @param ncols    [CA] nombre de columnes de la partitura / [EN] number of score columns
     * @param nrows    [CA] nombre de files de la partitura / [EN] number of score rows
     * @param parent   [CA] component pare / [EN] parent component
     * @param contr    [CA] controlador principal / [EN] main controller
     * @param cam      [CA] càmera (viewport) / [EN] camera (viewport)
     * @param nKeys    [CA] nombre de tecles (files visibles) / [EN] number of keys (visible rows)
     */
    public MyGridScore(int firstCol, int firstRow, int ncols, int nrows, MyComponent parent, MyController contr, MyCamera cam, int nKeys) {
        super(firstCol, firstRow, ncols, nrows, parent, contr);
        this.keyboard = null;
        this.nKeys = nKeys;
        this.controller = contr;
        this.cam = cam;
//        this.keyboard = keyboard;
        background = new BackgroundChordPlayer();
        this.grid = new MyGridSquare[this.nKeys + 2 * BUFFER][this.nCols];
        for (int row = 0; row < this.nKeys + 2 * BUFFER; row++) {
            for (int col = 0; col < this.nCols; col++) {
                grid[row][col] = null;
            }
        }
        boolean left = !this.isUseScreenKeyboardRight();
        this.currentCol = Settings.getInitialCurrentCol(left,this);
        setNumBeatsMeasure(Settings.getnBeatsMeasure());
        setBeatFigure(Settings.getBeatFigure());
        freezeBaseTimingParams();
        midiKey = ToneRange.getDefaultKey(); // midi
        scaleMode = ToneRange.getDefaultMode();
        choice = new MyChoice(this.controller);
        noteDisplayMode = NOTE_DISPLAY_HIDE;
        this.setDefaultDelay();
        usePentagramaStrips = true; // or choice based strips (false)
        chordSymbolLine = new HashMap<>();
        backgroundChordLine = new HashMap<>();
        messages = new HashMap<>();
        midiMessages = new HashMap<>();
        gridColorsHaveChanged = true;
    }

    /**
     * [CA] Restableix el retard (delay) al valor per defecte (= una quarter note).
     * <p>
     * [EN] Resets the delay to the default value (= one quarter note).
     */
    public final void setDefaultDelay(){
            this.delay = Settings.getDefaultDelay();
    }

    /**
     * [CA] Assigna el teclat de xilòfon associat a la graella.
     * <p>
     * [EN] Assigns the xylophone keyboard associated with the grid.
     *
     * @param keyb [CA] teclat de xilòfon / [EN] xylophone keyboard
     */
    public void setKeyboard(MyXiloKeyboard keyb) {
        this.keyboard = keyb;
    }

    /**
     * [CA] Cert quan {@code stopCol} correspon al contingut actual. Es
     * recalcula només en reproduir i en desar; qualsevol edició posterior el
     * torna invàlid i la doble barra deixa de dibuixar-se fins al pròxim play
     * o desat, per no mostrar un final que ja no és el de la partitura.
     * <p>
     * [EN] True when {@code stopCol} matches the current content. It is only
     * recomputed on play and on save; any later edit invalidates it and the
     * double bar stops being drawn until the next play or save, so it never
     * shows an end that is no longer the score's.
     */
    protected boolean stopMarkerValid = false;

    /**
     * @return [CA] cert si la doble barra és vigent / [EN] true if the double bar is up to date
     */
    public boolean isStopMarkerValid() {
        return stopMarkerValid;
    }

    /** [CA] Marca la doble barra com a caducada. / [EN] Marks the double bar as stale. */
    public void invalidateStopMarker() {
        stopMarkerValid = false;
    }

    /**
     * [CA] Afegeix una nota (SubSquare) a la cel·la indicada. Si la cel·la
     * no existeix, la crea. Retorna la cel·la modificada.
     * <p>
     * [EN] Adds a note (SubSquare) to the specified cell. Creates the cell
     * if it does not exist. Returns the modified cell.
     *
     *
     * Caduca la doble barra ({@code invalidateStopMarker}); un track no pot
     * tenir dues notes a la mateixa cel·la (vegeu {@code MyGridSquare.addNote}).
     * @param firstRow   [CA] fila de partitura / [EN] score row
     * @param firstCol   [CA] columna de partitura / [EN] score column
     * @param nCols      [CA] amplada de la nota / [EN] note width
     * @param nRows      [CA] alçada de la nota / [EN] note height
     * @param parent     [CA] component pare / [EN] parent component
     * @param contr      [CA] controlador / [EN] controller
     * @param score      [CA] graella / [EN] grid
     * @param cam        [CA] càmera / [EN] camera
     * @param channel    [CA] canal MIDI / [EN] MIDI channel
     * @param track      [CA] id del track / [EN] track id
     * @param volume     [CA] velocitat / [EN] velocity
     * @param is_visible [CA] visible a la partitura / [EN] visible in score
     * @param is_mutted  [CA] silenciada / [EN] muted
     * @param is_linked  [CA] lligada a la nota anterior / [EN] tied to previous note
     * @param is_dotted  [CA] puntejada / [EN] dotted
     * @return [CA] la cel·la modificada / [EN] the modified cell
     */
    public MyGridSquare addNoteToSquare(
            int firstRow, int firstCol, int nCols, int nRows, MyComponent parent, MyController contr, MyGridScore score, MyCamera cam,
            int channel, int track, int volume, boolean is_visible, boolean is_mutted, boolean is_linked, boolean is_dotted) {
        MyGridSquare sq = this.grid[firstRow + BUFFER][firstCol];
        if (sq == null) {
            sq = new MyGridSquare(firstCol, firstRow, nCols, nRows, parent, contr, score, cam);
        }
        sq.addNote(channel, track, volume, is_visible, is_mutted, is_linked, is_dotted);
        this.grid[firstRow + BUFFER][firstCol] = sq;
        invalidateStopMarker();
        return sq;
    }

    /**
     * [CA] Elimina una nota (SubSquare) de la cel·la indicada. Si la cel·la
     * queda buida, l'esborra de la graella. Retorna la SubSquare eliminada,
     * o null si no existia.
     * <p>
     * [EN] Removes a note (SubSquare) from the specified cell. If the cell
     * becomes empty, removes it from the grid. Returns the removed SubSquare,
     * or null if it did not exist.
     *
     *
     * Caduca la doble barra ({@code invalidateStopMarker}).
     * @param row     [CA] fila de partitura / [EN] score row
     * @param col     [CA] columna de partitura / [EN] score column
     * @param channel [CA] canal MIDI / [EN] MIDI channel
     * @param track   [CA] id del track / [EN] track id
     * @return [CA] la SubSquare eliminada, o null / [EN] the removed SubSquare, or null
     */
    public SubSquare removeNoteFromSquare(int row, int col, int channel, int track) {
        MyGridSquare sq = this.grid[row + BUFFER][col];
        if (sq == null) {
            return null;
        }
        SubSquare sbsq = sq.removeNote(channel, track);
        if (sq.getPoliNotes().isEmpty()) {
            this.grid[row + BUFFER][col] = null;
        }
        invalidateStopMarker();
        return sbsq;
    }

//    public MyGridSquare(int firstCol, int firstRow, int nCols, int nRows, MyComponent parent, MyController contr, MyGridScore score, MyCamera cam) {
//    public void addNote(int channel, int track, int volume, boolean is_visible, boolean is_mutted, boolean is_linked, boolean is_dotted) {
//    public SubSquare removeNote(int channel, int track) {
//
//    /**
//     * Copies the current grid and adds new columns to it, up to newnCols.
//     * (Currently, not used.)
//     *
//     * @param newnCols
//     */
//    public void addCols(int newnCols) {
//        this.subComponents.clear();
//        MyGridSquare[][] oldGrid = this.grid;
//        this.grid = new MyGridSquare[this.nKeys][newnCols];
//        for (int row = 0; row < nKeys; row++) {
//            for (int col = 0; col < nCols; col++) {
//                grid[row][col] = oldGrid[row][col];
//                this.add(grid[row][col]);
//            }
//        }
//        for (int row = 0; row < nKeys; row++) {
//            for (int col = nCols; col < newnCols; col++) {
//                grid[row][col] = new MyGridSquare(col, row, 1, Settings.getnRowsSquare(), this, this.controller, this, cam);
//                this.add(grid[row][col]);
//            }
//        }
//        this.nCols = newnCols;
//    }
//
    /**
     * [CA] Retorna la selecció de notes actives (plantilla) de la partitura.
     * <p>
     * [EN] Returns the score's active-note selection (template).
     *
     * @return [CA] el choice de la partitura / [EN] the score's choice
     */
    public MyChoice getChoice() {
        return choice;
    }

    /** [CA] Torna a calcular els colors de totes les cel·les (després d'un canvi de tema). */
    public void refreshAppearance() {
        for (int row = 0; row < nKeys; row++) {
            for (int col = 0; col < nCols; col++) {
                MyGridSquare sq = grid[row + BUFFER][col];
                if (sq != null) sq.refreshAppearance();
            }
        }
        this.updateStripsNKeyboard();
    }

    public void updateStripsNKeyboard() {
        this.updateStripsNKeyboard(this.usePentagramaStrips);
    }

    /**
     * [CA] Actualitza el color de les bandes i del teclat. Amb {@code pentagram}
     * cert, les línies del pentagrama es pinten de gris; amb fals, s'il·luminen
     * les notes de la plantilla ({@code choice}).
     * <p>
     * [EN] Updates the colour of the strips and the keyboard. When
     * {@code pentagram} is true the staff lines are painted grey; when false,
     * the notes of the template ({@code choice}) are highlighted.
     *
     * @param pentagram [CA] cert per a la vista Pentagrama, fals per a Plantilla /
     *                  [EN] true for the Staff view, false for the Template view
     */
    public void updateStripsNKeyboard(boolean pentagram) {
        this.usePentagramaStrips = pentagram;
        for (int row = 0; row < nKeys; row++) {
            int midi = ToneRange.keyIdToMidi(row);
            for (int col = 0; col < nCols; col++) {
                MyGridSquare sq = grid[row + BUFFER][col];
                if (sq != null) {
                    if (pentagram) {
                        grid[row + BUFFER][col].updateStrip(DrawKit.aparencaDePauta(midi));
                    } else {
                        grid[row + BUFFER][col].updateStrip(DrawKit.aparencaDelPatro(midi, choice.getChoiceListAt(col)));
                    }
                }
            }
        }
        this.controller.getKeyboard().resetDimensions();
    }

    /**
     * Computes the number of columns that make up a page, based on the num
     * squares per beat, and the num beats per measure.
     *
     * @return [CA] columnes que ocupa una pàgina / [EN] columns making up a page
     */
    public int getNumColsPage() {
        if (cam == null) {
            throw new NullPointerException("The camera should be created before calling MyGridScore::getNumColsPage()");
        }
        // Usa els valors base congelats (baseNColsBeat / baseNBeatsMeasure) per garantir
        // que la mida de pàgina sigui consistent independentment dels canvis mid-score
        // que applyChangesAt hagi aplicat a numBeatsMeasure.
        int colsBeat    = (baseNColsBeat     > 0) ? baseNColsBeat     : Settings.getnColsBeat();
        int beatsMeasure = (baseNBeatsMeasure > 0) ? baseNBeatsMeasure : numBeatsMeasure;
        int colsPerMeasure = colsBeat * beatsMeasure;
        if (colsPerMeasure <= 0) colsPerMeasure = 1;
        int numMeasuresPage = cam.getnCols() / colsPerMeasure;
        int numColsPage = numMeasuresPage * colsPerMeasure;
        return numColsPage;
    }

    public int getnKeys() {
        return nKeys;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public boolean isGridColorsHaveChanged() {
        return gridColorsHaveChanged;
    }

    public void setGridColorsHaveChanged(boolean gridColorsHaveChanged) {
        this.gridColorsHaveChanged = gridColorsHaveChanged;
    }
    
    

    /**
     * getter.
     *
     * @return [CA] la matriu de cel·les (inclou les files de BUFFER) / [EN] the cell matrix (BUFFER rows included)
     */
    public MyGridSquare[][] getGrid() {
        return grid;
    }

    public BackgroundChordPlayer getBackground() {
        return background;
    }

    public void setBackground(BackgroundChordPlayer background) {
        this.background = background;
    }

    /**
     * getter.
     *
     * @return [CA] columna dreta de la vista actual / [EN] rightmost column of the current view
     */
    public synchronized int getCurrentCol() {
        return currentCol;
    }

    /**
     * setter.
     *
     * @param currentCol [CA] nova columna dreta de la vista / [EN] new rightmost column of the view
     */
    public synchronized void setCurrentCol(int currentCol) {
        this.currentCol = currentCol;
    }

    public synchronized void incrementCurrentCol() {
        this.currentCol++;
    }

//    public void updateCurrentCol() {
//        this.currentCol++;
//    }
//
    /**
     * Given the position of a column in the score, it returns its position in
     * the camera.
     *
     * @param scoreCol [CA] columna de partitura / [EN] score column
     * @return [CA] columna equivalent dins la càmera / [EN] equivalent column inside the camera
     */
    public int getCamCol(int scoreCol) {
        int camCol = scoreCol + cam.getnCols() - getCurrentCol() + getFirstParentCol();
        return camCol;
    }

    /**
     * Given the position of a columns in the camera, it returns its position in
     * the score.
     *
     * @param camCol [CA] columna de càmera / [EN] camera column
     * @return [CA] columna equivalent dins la partitura / [EN] equivalent column inside the score
     */
    public int getScoreCol(int camCol) {
        int scoreCol = camCol - getFirstParentCol() - cam.getnCols() + getCurrentCol();
        Utilities.printOutWithPriority(false,"MyGridScore::getScoreCol(): camCol = "+camCol+" currentCol = "+getCurrentCol()+" scoreCol = "+scoreCol);
        return scoreCol;
    }

    /**
     * Given the position of a row in the score, it returns its position in the
     * camera.
     *
     * @param scoreRow [CA] fila de partitura / [EN] score row
     * @return [CA] fila equivalent dins la càmera / [EN] equivalent row inside the camera
     */
    public int getCamRow(int scoreRow) {
        int camRow = scoreRow + getParentFirstRow();
        return camRow;
    }

    /**
     * Given the position of a row in the camera, it returns its position in the
     * score.
     *
     * @param camRow [CA] fila de càmera / [EN] camera row
     * @return [CA] fila equivalent dins la partitura / [EN] equivalent row inside the score
     */
    public int getScoreRow(int camRow) {
        int scoreRow = -getParentFirstRow() + camRow;
        return scoreRow;
    }

    /**
     * Given a column in the score, it returns its absolute X position in the
     * screen (in pixels).
     *
     * @param scoreCol [CA] columna de partitura / [EN] score column
     * @return [CA] posició X absoluta en píxels / [EN] absolute X position in pixels
     */
    @Override
    public double getScreenX(int scoreCol) {
        return cam.getScreenX(getCamCol(scoreCol));
    }

    /**
     * [CA] Com {@link #getScreenX(int)}, però aplicant la compressió horitzontal
     * fit-anacrusis quan {@code drawCurrentCam()} (mode impressió) l'ha activat
     * per a la pàgina actual. Usat només pel camí d'impressió/exportació
     * ({@code drawSquare}, {@code drawBeatLine}, {@code drawMeasureLine}).
     * <p>
     * [EN] Like {@link #getScreenX(int)}, but applying the fit-anacrusis
     * horizontal compression when {@code drawCurrentCam()} (print mode) has
     * activated it for the current page. Used only by the print/export path
     * ({@code drawSquare}, {@code drawBeatLine}, {@code drawMeasureLine}).
     *
     * @param scoreCol [CA] columna de partitura / [EN] score column
     * @return [CA] posició X en píxels, amb la compressió fit aplicada / [EN] X position in pixels, with fit compression applied
     */
    private double getPrintScreenX(int scoreCol) {
        if (this.printFitActive) {
            // Mateix floor abans d'escalar i round després que el bloc de línies en
            // screen-space de draw() i de MyChordSymbolLine/MyLyrics (CLAUDE.md:
            // compensació de compressió fit): cal el mateix ordre d'operacions
            // perquè els píxels resultants coincideixin exactament entre franges.
            int offX = (int) Math.floor(scoreCol * Settings.getColWidth());
            return this.printFitX1 + Math.round((offX - this.printFitX2) * this.printFitScaleX);
        }
        return getScreenX(scoreCol);
    }

    public double getOffScreenScreenX(int scoreCol) {
        return scoreCol * Settings.getColWidth();
//        return (Settings.getnColsCam()+scoreCol-getCurrentCol()) * Settings.getColWidth();
    }

    public double getOffScreenScreenY(int scoreRow) {
        return 0 + scoreRow * Settings.getRowHeight();
//        int camRow = scoreRow;
//        double screenY = cam.getScreenY(camRow);
//        return screenY;
    }

    /**
     * Given a row in the score, it returns its absolute Y position in the
     * screen (in pixels).
     *
     * @param scoreRow [CA] fila de partitura / [EN] score row
     * @return [CA] posició Y absoluta en píxels / [EN] absolute Y position in pixels
     */
    @Override
    public double getScreenY(int scoreRow) {
        int camRow = getCamRow(scoreRow);
        double screenY = cam.getScreenY(camRow);
        return screenY;
    }

    /**
     * getter.
     *
     * @return [CA] tònica en MIDI, normalitzada dins el rang del teclat / [EN] tonic as MIDI, normalised into the keyboard range
     */
    public int getMidiKey() {
        while (midiKey > ToneRange.getHighestMidi()) {
            midiKey -= 12;
        }
        while (midiKey < ToneRange.getLowestMidi()) {
            midiKey += 12;
        }
        return midiKey;
    }

    /**
     * setter.
     *
     * @param midiKey [CA] nota MIDI de la tònica / [EN] MIDI note of the tonic
     */
    public void setMidiKey(int midiKey) {
        this.midiKey = midiKey;
    }

    public char getScaleMode() {
        return scaleMode;
    }

    public void setScaleMode(char scaleMode) {
        this.scaleMode = scaleMode;
    }

    /**
     * setter.
     *
     * @param choice [CA] la nova selecció de notes actives / [EN] the new active-note selection
     */
    public void setChoice(MyChoice choice) {
        this.choice = choice;
    }

    public void setChoice(Integer[] array) {
        this.choice.setChoiceList(Arrays.asList(array));
    }

    public void setUseMobileDo(boolean useMobileDo) {
        this.useMobileDo = useMobileDo;
    }

    /**
     * getter.
     *
     * @return [CA] manera de rotular les notes (NOTE_DISPLAY_*) / [EN] note labelling mode (NOTE_DISPLAY_*)
     */
    public int getNoteDisplayMode() {
        return noteDisplayMode;
    }

    /**
     * setter.
     *
     * @param noteDisplayMode [CA] un de {@code NOTE_DISPLAY_NAMES/INTERV/DEGREE/ANGLO/HIDE} / [EN] one of {@code NOTE_DISPLAY_NAMES/INTERV/DEGREE/ANGLO/HIDE}
     */
    public void setNoteDisplayMode(int noteDisplayMode) {
        this.noteDisplayMode = noteDisplayMode;
    }

    /**
     * [CA] Compatibilitat: {@code true} si es mostra qualsevol informació de nota
     * (nom, interval, grau o nom anglosaxó), {@code false} si està amagada.
     * <p>
     * [EN] Compatibility: {@code true} if any note information is shown
     * (name, interval, degree or Anglo-Saxon name), {@code false} if hidden.
     *
     * @return [CA] cert si es mostra informació de nota / [EN] true if note information is shown
     */
    public boolean isShowNoteNames() {
        return noteDisplayMode != NOTE_DISPLAY_HIDE;
    }

    /**
     * [CA] Compatibilitat: {@code true} fixa el mode a NAMES, {@code false} el fixa a HIDE.
     * <p>
     * [EN] Compatibility: {@code true} sets the mode to NAMES, {@code false} sets it to HIDE.
     *
     * @param showNoteNames [CA] cert per mostrar els noms, fals per amagar-los / [EN] true to show names, false to hide them
     */
    public void setShowNoteNames(boolean showNoteNames) {
        this.noteDisplayMode = showNoteNames ? NOTE_DISPLAY_NAMES : NOTE_DISPLAY_HIDE;
    }

    /**
     * [CA] Retorna l'etiqueta a escriure a la cel·la de la nota MIDI donada, segons
     * {@code noteDisplayMode}: nom (mode NAMES), interval en semitons 0..11 (mode
     * INTERV) o grau diatònic amb alteració (mode DEGREE) relatius a la tonalitat
     * actual ({@code getMidiKey()}), o nom anglosaxó absolut (mode ANGLO, p.ex. "Eb",
     * independent de la tonalitat).
     * <p>
     * [EN] Returns the label to write in the given MIDI note's square, according to
     * {@code noteDisplayMode}: name (NAMES mode), interval in semitones 0..11
     * (INTERV mode) or diatonic degree with alteration (DEGREE mode), relative to
     * the current key ({@code getMidiKey()}), or absolute Anglo-Saxon name (ANGLO
     * mode, e.g. "Eb", independent of the key).
     *
     * @param midi [CA] valor MIDI de la nota / [EN] MIDI note value
     * @return [CA] etiqueta a mostrar / [EN] label to display
     */
    private String getNoteLabel(int midi) {
        switch (this.noteDisplayMode) {
            case NOTE_DISPLAY_INTERV:
                return ToneRange.getIntervalName(midi, this.getMidiKey());
            case NOTE_DISPLAY_DEGREE:
                return ToneRange.getDegreeName(midi, this.getMidiKey());
            case NOTE_DISPLAY_ANGLO:
                return ToneRange.getAngloName(midi);
            default:
                String name = ToneRange.getNoteName(midi, this.getMidiKey());
                return name.substring(0, name.length() - 1);
        }
    }

    public boolean isFitAnacrusisScore() { return fitAnacrusis; }
    public void setFitAnacrusisScore(boolean v) { this.fitAnacrusis = v; }

    /**
     * getter.
     *
     * @return [CA] cert si es mostren les bandes de pentagrama / [EN] true if the staff strips are shown
     */
    public boolean isShowPentagramaStrips() {
        return usePentagramaStrips;
    }

    /**
     * setter.
     *
     * @param showPentagramaStrips [CA] cert per mostrar les bandes de pentagrama / [EN] true to show the staff strips
     */
    public void setUsePentagramaStrips(boolean showPentagramaStrips) {
        this.usePentagramaStrips = showPentagramaStrips;
    }

    /**
     * getter.
     *
     * @return [CA] files de la graella / [EN] rows of the grid
     */
    public int getNumRows() {
        return nRows;
    }

    /**
     * getter.
     *
     * @return [CA] columnes de la graella / [EN] columns of the grid
     */
    public int getNumCols() {
        return nCols;
    }

    /**
     * getter.
     *
     * @return [CA] acords de fons per columna / [EN] background chords by column
     */
    public Map<Integer, Chord> getChordLine() {
        return backgroundChordLine;
    }

    /**
     * getter.
     *
     * @return [CA] símbols d'acord per columna / [EN] chord symbols by column
     */
    public Map<Integer, Chord> getChordSimbolLine() {
        return chordSymbolLine;
    }

    /**
     * getter.
     *
     * @return [CA] missatges de text per columna / [EN] text messages by column
     */
    public Map<Integer, String> getMessages() {
        return messages;
    }

    /**
     * getter.
     *
     * @return [CA] missatges MIDI per columna / [EN] MIDI messages by column
     */
    public Map<Integer, ArrayList<MidiMessage>> getMidiMessages() {
        return midiMessages;
    }

    /**
     * Creates a grid of new grid squares, set to off, clears the background
     * sound, and resets the chord symbol line, the background chord line, the
     * messages and the midi messages.
     *
     */
    public void clearScore() {
        this.subComponents.clear();
        this.grid = new MyGridSquare[this.nKeys + 2 * BUFFER][this.nCols];
//        for (int row = 0; row < nKeys; row++) {
//            for (int col = 0; col < nCols; col++) {
//                grid[row][col] = new MyGridSquare(col, row, 1, Settings.getnRowsSquare(), this, this.controller, this, cam);
//                this.add(grid[row][col]);
//            }
//        }
        this.background.clear();
        chordSymbolLine = new HashMap<>();
        backgroundChordLine = new HashMap<>();
        messages = new HashMap<>();
        midiMessages = new HashMap<>();
        // Marcadors de posició, en l'idioma de la interfície: es veuen als
        // botons de metadades i el títol és la base del nom de fitxer que
        // proposen Desa i PDF. El que ja porta un fitxer desat no es toca mai:
        // això només val per a la partitura nova.
        title = I18n.t("score.default.title");
        author = I18n.t("score.default.author");
        description = I18n.t("score.default.description");
        gridColorsHaveChanged = true;
        setNumBeatsMeasure(Settings.getnBeatsMeasure());
        setBeatFigure(Settings.getBeatFigure());
        freezeBaseTimingParams();
        clearChangeMap();
    }

    /**
     * Sets the notes for a random score.
     *
     */
    public void randomScore() {
        for (int row = 0; row < nKeys; row++) {
            for (int col = 0; col < nCols; col++) {
                if (Utilities.tossCoin()) {
                    MyTrack tr = this.controller.getMixer().getCurrentTrack();
                    tr.oneNoteMore();
                    this.addNoteToSquare(row, col, 1, Settings.getnRowsSquare(), (MyComponent) this, this.controller, this, this.controller.getCam(),
                            this.controller.getMixer().getCurrentChannelOfCurrentTrack(), this.controller.getMixer().getCurrentTrackId(),
                            this.controller.getMixer().getCurrentTrack().getVelocity(), true, false, false, false);
                    // grid[row][col].setOn();
                } else {
                    removeNoteFromSquare(row, col, this.controller.getMixer().getCurrentChannelOfCurrentTrack(), this.controller.getMixer().getCurrentTrackId());
                }
            }
        }
        this.controller.getAllPurposeScore().setLastColWritten(nCols);
    }

    /**
     * getter.
     *
     * @return [CA] figura del beat (4 = negra, 8 = corxera...) / [EN] beat figure (4 = quarter, 8 = eighth...)
     */
    public int getBeatFigure() {
        return beatFigure;
    }

    /**
     * setter.
     *
     * @param beatFigure [CA] figura del beat (4 = negra, 8 = corxera...) / [EN] beat figure (4 = quarter, 8 = eighth...)
     */
    public final void setBeatFigure(int beatFigure) {
        this.beatFigure = beatFigure;
        Settings.setBeatFigure(beatFigure);
    }

    public final int getDelay(boolean left) {
        if (left)
            return 0;
        return delay;
    }

    public void setDelay(int delay) {
        this.delay = delay;
    }

    private boolean drawNewCol = false;

    public boolean isDrawNewCol() {
        return drawNewCol;
    }

    public void setDrawNewCol(boolean drawNewCol) {
        this.drawNewCol = drawNewCol;
    }

    private boolean redrawFullGrid = true;

    public boolean isRedrawFullGrid() {
        return redrawFullGrid;
    }

    public void setRedrawFullGrid(boolean redrawFullGrid) {
        this.redrawFullGrid = redrawFullGrid;
    }

    private BufferedImage offscreenImage;
    private Graphics2D offscreenGraphics;

    public BufferedImage getOffscreenImage() {
        return offscreenImage;
    }

    public Graphics2D getOffscreenGraphics() {
        return offscreenGraphics;
    }

    public void setOffscreenImage(BufferedImage offscreenImage) {
        this.offscreenImage = offscreenImage;
    }
    private static int countInits = 0;

    public void initOffscreen() {
        if (offscreenGraphics != null) {
            offscreenGraphics.dispose();
        }
        int w = (int) (this.getNColsBuffer() * Settings.getColWidth());
        int h = (int) (this.getnKeys() * Settings.getRowHeight() * Settings.getnRowsSquare());
        offscreenImage = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        offscreenGraphics = offscreenImage.createGraphics();
        DrawKit.preparaOffscreen(offscreenGraphics);
//        offscreenGraphics.setColor(Color.RED);
//        offscreenGraphics.setStroke(new BasicStroke(7));
//        offscreenGraphics.drawRect(0, 0, this.offscreenImage.getWidth() - 1, this.offscreenImage.getHeight() - 1);
        countInits++;
        Utilities.printOutWithPriority(false, "MyGridScore::initOffscreen: countInits = " + countInits);
        //offscreenGraphics.dispose();
        //this.setRedrawFullGrid(true);
        this.drawFullGridinOffscreen();
    }

// provisional
//    public void shiftAndDrawNewColumn() {
//        int colWidth = (int) Settings.getColWidth();
//        int rowHeight = (int) Settings.getRowHeight();
//        int totalWidth = this.offscreenImage.getWidth();
//        int totalHeight = this.offscreenImage.getHeight();
//
//        // Desplaça la imatge cap a l'esquerra
////        this.offscreenGraphics.copyArea(colWidth, 0, totalWidth - colWidth, totalHeight, -colWidth, 0);
//
//        // Pinta nova columna a la dreta
//       int col = this.nCols - 1;
////        for (int row = 0; row < nKeys; row++) {
////            grid[row][getCurrentCol()].draw(this.offscreenGraphics); // o adapta 'draw' per a coordenades absolutes
////        }
////
////        for (int range = -20; range <= col +3;range++){ // getCurrentCol()
////         for (int row = 0; row < nKeys; row++) {
////        int screenX = (int) Math.round(this.getOffScreenScreenX(this.grid[row][range].scoreCol));
////        int screenY = (int) Math.round(this.getOffScreenScreenY(this.grid[row][range].scoreRow*nRows));
////        this.width = Settings.getColWidth()*nCols;
////        this.height = Settings.getRowHeight()*nRows;
////        int wdth = (int) Math.ceil(this.width); // getComponentWidth();
////        int hght = (int) Math.ceil(this.height); // getComponentHeight();
////        //System.out.println("MyGridSquare::Draw: hght = "+(int) hght);
////        //this.updateState();
////        offscreenGraphics.setColor(Color.BLACK);
////        offscreenGraphics.fillRect((int) screenX, (int) screenY, (int) wdth, (int) hght);
////
//////            grid[row][getCurrentCol()].draw(this.offscreenGraphics); // o adapta 'draw' per a coordenades absolutes
////        }
////    }
////        // Línies de mesura o beats
//        if ((col % Settings.getnColsBeat()) == 0) {
//            drawBeatLine(col, this.offscreenGraphics);
//        }
//        if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
//            drawMeasureLine(col, this.offscreenGraphics);
//        }
//    }
    private int lastColDrawn = this.getCurrentCol();

    public int getLastColDrawn() {
        return lastColDrawn;
    }

    public void setLastColDrawn(int lastColDrawn) {
        this.lastColDrawn = lastColDrawn;
    }

    private static int countNewCol = 1;

//    public void drawNewColInOffscreen_old() {
//        synchronized (offscreenGraphics) {
//            Utilities.printOutWithPriority(3, "MyGridScore::drawNewColInOffscreen: countNewCol = " + countNewCol++);
//            int ccol = this.getCurrentCol();
//            int lcol = this.getLastColDrawn();
//            int colWidth = (int) Settings.getColWidth();
//            int rowHeight = (int) Settings.getRowHeight();
//            int imageWidth = offscreenImage.getWidth();
//            int imageHeight = offscreenImage.getHeight();
//
//            // 💨 Desplaça tot cap a l'esquerra una columna
//            offscreenGraphics.copyArea(colWidth, 0, // origin 
//                    imageWidth - colWidth, imageHeight, // size
//                    -colWidth, 0); // destination
//
//            Utilities.printOutWithPriority(5, "MyGridScore::drawNewColOffScreen  x, y, w, h = " + (imageWidth - colWidth) + ", " + "0" + ", " + colWidth + ", " + imageHeight);
//
//            int ini = Math.min(lcol +1  - this.delay, this.nCols);
//
////                if ((pos % Settings.getnColsBeat()) == 0) {
////                    drawBeatLine(pos, offscreenGraphics);
////                }
////                if ((pos % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
////                    drawMeasureLine(pos, offscreenGraphics);
////                }
////
//            for (int col = ini; col < ccol; col++) {
//                offscreenGraphics.setColor(getPlatformColor(dodecagraphone.model.color.Color.BLACK));
//                for (int row = 0; row < nKeys; row++) {
//                    grid[row][col].draw(offscreenGraphics);
//                    grid[row][col-1].draw(offscreenGraphics);
//                    grid[row][col-2].draw(offscreenGraphics);
//                }
//                //                  }
//
//                if ((col % Settings.getnColsBeat()) == 0) {
//                    drawBeatLine(col, offscreenGraphics);
//                }
//                if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
//                    drawMeasureLine(col, offscreenGraphics);
//                }
//
//                Utilities.printOutWithPriority(3, "MyGridScore::drawNewColInOffScreen  col = " + col);
//
//                // offscreenGraphics.setColor(Color.YELLOW);
//                // Aquest és el rectangle que entra nou per la dreta
//                //offscreenGraphics.fillRect(imageWidth - colWidth, 0, colWidth, imageHeight);
//            }
//            setLastColDrawn(ccol-1);
//        }
//    }
    //-------------------
    //        // 🔚 Calcula la nova columna (és la que entra per la dreta)
    //        int col = Math.min(this.getCurrentCol() - this.delay, this.nCols - 1);
    //
    //        // 🧱 Dibuixa només la nova columna al final
    //        for (int row = 0; row < nKeys; row++) {
    //            grid[row][col].draw(offscreenGraphics);
    //        }
    //
    //        // 🧭 Línies de beat i compàs
    //        if ((col % Settings.getnColsBeat()) == 0) {
    //            drawBeatLine(col, offscreenGraphics);
    //        }
    //        if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
    //            drawMeasureLine(col, offscreenGraphics);
    //        }
    //
    //        // 🖼️ Repaint només de l'àrea dreta
    //        int x = imageWidth - colWidth;
    //        int y = 0;
    //        int w = colWidth;
    //        int h = imageHeight;
    //
    //        this.controller.getUi().repaint(); //repaint(x, y, w, h);
    //    public void slideAndDrawNewCol(int newCol) {
    //        Graphics2D g = (Graphics2D) this.getGraphics(); // O d'un BufferedImage si fas doble buffer
    //
    //        int colWidth = (int) Settings.getColWidth();
    //        int cellHeight = (int) Settings.getRowHeight();
    //        int camCols = Settings.getnColsCam();
    //        int camWidth = camCols * colWidth;
    //        int camHeight = nKeys * cellHeight;
    //
    //        // 🧭 Calcula posicions
    //        int offsetX = 0;
    //        int offsetY = 0;
    //
    //        // 💨 Copia la zona visible cap a l'esquerra
    //        g.copyArea(offsetX + colWidth, offsetY, camWidth - colWidth, camHeight, -colWidth, 0);
    //
    //        // 🧱 Dibuixa la nova columna dreta
    //        for (int row = 0; row < nKeys; row++) {
    //            grid[row][newCol].draw(g);
    //        }
    //
    //        // 🧭 Línies de beat/compàs
    //        if ((newCol % Settings.getnColsBeat()) == 0) {
    //            drawBeatLine(newCol, g);
    //        }
    //        if ((newCol % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
    //            drawMeasureLine(newCol, g);
    //        }
    //    }
    //    @Override
    //    public void draw(Graphics2D g) {
    //            int colWidth = (int) Settings.getColWidth();
    //            int cellHeight = (int) Settings.getRowHeight();
    //
    //            int camCols = Settings.getnColsCam();
    //            int camWidth = camCols * colWidth;
    //            int camHeight = nKeys * cellHeight;
    //
    //            int offsetX = 0; // posició X d'inici de la càmera
    //            int offsetY = 0; // posició Y si hi ha
    //
    //            // 🔁 Desplaça la zona ja dibuixada cap a l'esquerra
    //            g.copyArea(offsetX + colWidth, offsetY, camWidth - colWidth, camHeight, -colWidth, 0);
    //
    //            // 🧱 Només dibuixa la nova columna dreta
    //            int newCol = getScoreCol(0); // columna nova a afegir
    //            if (newCol < 0) newCol = 0;
    //
    //            for (int row = 0; row < nKeys; row++) {
    //                    grid[row][newCol].draw(g);
    //            }
    //
    //            // 🧭 Redibuixa línies de compàs i pulsació si cal
    //            if ((newCol % Settings.getnColsBeat()) == 0) {
    //                    drawBeatLine(newCol, g);
    //            }
    //            if ((newCol % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
    //                    drawMeasureLine(newCol, g);
    //            }
    //    }
    //    
    //    @Override
    //    public void draw_original(Graphics2D g) {
    //        int firstDrawCol = getScoreCol(0);
    //        if (firstDrawCol < 0) {
    //            firstDrawCol = 0;
    //        }
    //        //this.nCols = Settings.getnColsCam();
    //        int first = Math.min(this.getCurrentCol() - this.delay, this.nCols);
    //        int col = first;
    //        if ((col % Settings.getnColsBeat()) == 0) {
    //            drawBeatLine(col, g);
    //        }
    //        if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
    //            drawMeasureLine(col, g);
    //        }
    //        for (col = first - 1; col >= firstDrawCol; col--) {
    //            for (int row = 0; row < nKeys; row++) {
    //                grid[row][col].draw(g);
    //            }
    //            if ((col % Settings.getnColsBeat()) == 0) {
    //                drawBeatLine(col, g);
    //            }
    //            if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
    //                drawMeasureLine(col, g);
    //            }
    //        }
    //        col = nCols;
    //        if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
    //            drawMeasureLine(col, g);
    //        }
    //    }
    private int countDrawFull = 1;

    /** Draws the semi-transparent selection rectangle onto g (offscreen coordinates). */
    private void drawSelectionOverlay(Graphics2D g) {
        if (controller == null || !controller.isSelectionActive()) return;
        int r1 = Math.min(controller.getSelStartRow(), controller.getSelEndRow());
        int r2 = Math.max(controller.getSelStartRow(), controller.getSelEndRow());
        int c1 = Math.min(controller.getSelStartCol(), controller.getSelEndCol());
        int c2 = Math.max(controller.getSelStartCol(), controller.getSelEndCol());
        int sx = (int)(c1 * Settings.getColWidth());
        int sy = (int)(r1 * Settings.getRowHeight() * Settings.getnRowsSquare());
        int sw = (int)((c2 - c1 + 1) * Settings.getColWidth());
        int sh = (int)((r2 - r1 + 1) * Settings.getRowHeight() * Settings.getnRowsSquare());
        DrawKit.seleccio(g, sx, sy, sw, sh);
    }

    /**
     * [CA] Redibuixa TOTA la graella al buffer offscreen: esborra el buffer amb
     * blanc i torna a pintar cada cel·la. És l'operació més cara del dibuix;
     * per a la vista actual n'hi ha prou amb {@link #drawCurrentCamInOffscreen()},
     * i per a un interval concret amb {@link #drawColRangeInOffscreen(int, int)}.
     * <p>
     * [EN] Redraws the WHOLE grid into the offscreen buffer: clears it to white
     * and repaints every cell. It is the most expensive drawing operation; for
     * the current view {@link #drawCurrentCamInOffscreen()} is enough, and for a
     * given range {@link #drawColRangeInOffscreen(int, int)}.
     */
    public void drawFullGridinOffscreen() {
        java.awt.Component panel = (controller != null && controller.getUi() != null)
                ? controller.getUi().getPanel() : null;
        if (panel != null) panel.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
        synchronized (offscreenGraphics) {
            // Esborrem el buffer sencer per eliminar línies divisòries antigues
            // (les línies de compàs poden deixar píxels residuals si el compàs ha canviat).
            DrawKit.fons(offscreenGraphics, 0, 0, offscreenImage.getWidth(), offscreenImage.getHeight());

            int firstDrawCol = 0;
            int lastDrawCol  = this.getNColsBuffer();
            int numCols      = lastDrawCol;

            // Calcula línies de beat/compàs tenint en compte canvis mid-score
            boolean[] isBeat    = new boolean[numCols + 1];
            boolean[] isMeasure = new boolean[numCols + 1];
            computeBeatMeasureLines(numCols + 1, isBeat, isMeasure);

            Utilities.printOutWithPriority(false, "MyGridScore::drawFullGridInOffscreen first, last = " + firstDrawCol + ", " + (lastDrawCol - 1) + ", countDrawFull = " + countDrawFull++);
            for (int col = lastDrawCol - 1; col >= firstDrawCol; col--) {
                for (int row = 0; row < nKeys; row++) {
                    this.drawSquare(row, col, offscreenGraphics);
                }
            }
            drawSelectionOverlay(offscreenGraphics);
            setGridColorsHaveChanged(false);
        }
        } finally {
            if (panel != null) panel.setCursor(Cursor.getDefaultCursor());
        }
    }

    /**
     * [CA] Redibuixa a l'offscreen només l'interval de columnes indicat. Serveix
     * per a operacions que escriuen notes fora de la vista actual (enganxar un
     * fragment que abasta una pàgina nova): {@code drawCurrentCamInOffscreen()}
     * només cobreix la càmera i {@code drawFullGridinOffscreen()} és massa lent
     * en partitures grans.
     * <p>
     * [EN] Redraws only the given column range into the offscreen buffer. Used
     * by operations that write notes outside the current view (pasting a
     * fragment spanning a new page): {@code drawCurrentCamInOffscreen()} only
     * covers the camera and {@code drawFullGridinOffscreen()} is too slow on
     * large scores.
     *
     * @param firstCol [CA] primera columna a redibuixar / [EN] first column to redraw
     * @param lastCol  [CA] última columna a redibuixar (inclosa) / [EN] last column to redraw (inclusive)
     */
    public void drawColRangeInOffscreen(int firstCol, int lastCol) {
        if (offscreenGraphics == null) return;
        synchronized (offscreenGraphics) {
            int first = Math.max(0, firstCol);
            int last  = Math.min(lastCol, Math.min(nCols, getNColsBuffer()) - 1);
            for (int col = last; col >= first; col--) {
                for (int row = 0; row < nKeys; row++) {
                    this.drawSquare(row, col, offscreenGraphics);
                }
            }
            drawSelectionOverlay(offscreenGraphics);
        }
    }

    // Podem ajuntar-lo amb drawFullGridInOffscreen(), canviant paràmetres.
    public void drawCurrentCamInOffscreen() {
        synchronized (offscreenGraphics) {
            int ccol = getCurrentCol();
            int firstDrawCol = Math.max(0, ccol - Settings.getnColsCam());
            int lastDrawCol = ccol;//Math.min(ccol-delay, nCols);
            // Quan fit+anacrusis és actiu, la vista mostra fins a un compàs extra
            // (sencer a la primera pàgina, i menys si la reproducció s'ha aturat
            // dins del primer compàs); cal redibuixar tot el que es veu.
            MyCamera.ViewWindow view = cam.getViewWindow();
            if (view.isScaled()) {
                firstDrawCol = Math.max(0, (int) Math.floor(view.startCol));
                lastDrawCol = Math.min(nCols,
                        (int) Math.ceil(view.startCol + view.spanCols));
            }

            //------------------------------------
            boolean left = !this.isUseScreenKeyboardRight();
            int firstColToDraw;
            int x1, x2;
            int y1;//  = (int) Math.round(this.cam.getScreenY(Settings.getScoreFirstRow())); //Settings.getCamFirstRow();
            int w, w2;
            int h;
            if (left) {
                int ncolscam = Settings.getnColsCam();
                x1 = (int) (firstDrawCol * Settings.getColWidth()); // (int) Math.round(this.cam.getScreenX(firstDrawCol));//Settings.getCamFirstCol(this.isUseScreenKeyboardRight());
                y1 = 0; //(int) Math.round(this.cam.getScreenY(Settings.getScoreFirstRow())); //Settings.getCamFirstRow();
                w = (int) Math.ceil(this.cam.getWidth());//(int) this.getWidth();
                h = (int) Math.ceil(nKeys * Settings.getRowHeight() * Settings.getnRowsSquare());
                firstColToDraw = firstDrawCol; // (int) Math.max(0,getCurrentCol()-Settings.getnColsCam());
                int lastColToDraw = lastDrawCol; // getCurrentCol();
                x2 = (int) Math.round(firstColToDraw * Settings.getColWidth());
                w2 = (int) Math.ceil((lastColToDraw - firstColToDraw) * Settings.getColWidth());
            } else {
                int ncolscam = Settings.getnColsCam();
                int firstCamColIn = Math.max(0, -Settings.getnColsCam() + getCurrentCol());
                int actualWidthInCols = Settings.getnColsCam() - firstCamColIn;
                x1 = (int) (firstDrawCol * Settings.getColWidth());//Settings.getCamFirstCol(this.isUseScreenKeyboardRight());
                y1 = 0; // (int) Math.round(this.cam.getScreenY(Settings.getScoreFirstRow())); //Settings.getCamFirstRow();
                w = (int) Math.ceil(actualWidthInCols * Settings.getColWidth());//(int) this.getWidth();
                h = (int) Math.ceil(nKeys * Settings.getRowHeight() * Settings.getnRowsSquare());
                firstColToDraw = firstDrawCol; // (int) Math.max(0,getCurrentCol()-Settings.getnColsCam());
                int lastColToDraw = lastDrawCol; // getCurrentCol();
                x2 = (int) (firstColToDraw * Settings.getColWidth());
                w2 = (int) ((lastColToDraw - firstColToDraw) * Settings.getColWidth());
                Utilities.printOutWithPriority(false, "MyGridScore::drawCurrentCamInOffscreen(): left = " + left + ", firstInCamx,colsWidth,first,last = "
                        + firstCamColIn + "," + actualWidthInCols + "," + firstDrawCol + "," + lastDrawCol);
            }

            Utilities.printOutWithPriority(false, "MyGridScore::drawCurrentCamInOffscreen(): left = " + left + ", x1,y1,w,h = "
                    + x1 + "," + y1 + "," + w + "," + h);

            Graphics2D g = offscreenGraphics;
//            Stroke old = g.getStroke();
//            g.setStroke(new BasicStroke((float) 7));
//            g.setColor(Color.RED);
//            //g.drawRect(x1,y1,w,h);
//            g.setStroke(old);
            // if (true) return;

            //------------------------------------------
            // Calcula línies de beat/compàs tenint en compte canvis mid-score
            boolean[] isBeat    = new boolean[nCols + 1];
            boolean[] isMeasure = new boolean[nCols + 1];
            computeBeatMeasureLines(nCols + 1, isBeat, isMeasure);

            for (int col = lastDrawCol - 1; col >= firstDrawCol; col--) {
                for (int row = 0; row < nKeys; row++) {
                    this.drawSquare(row, col, offscreenGraphics);
                }
            }
            drawSelectionOverlay(offscreenGraphics);
            Utilities.printOutWithPriority(false, "MyGridScore::drawCurrentCamInOffscreen first, last = " + firstDrawCol + ", " + (lastDrawCol - 1) + ", countDrawFull = " + countDrawFull++);
        }
    }
    public void drawCurrentCam(Graphics2D g) { // directa i no offScreen
            int ccol = getCurrentCol();
            int firstDrawCol = Math.max(0, ccol - Settings.getnColsCam());
            int lastDrawCol = ccol;//Math.min(ccol-delay, nCols);

            //------------------------------------
            boolean left = !this.isUseScreenKeyboardRight();
            this.printFitActive = false;
            this.printFitScaleX = 1.0;
            int firstColToDraw;
            int x1, x2;
            int y1;//  = (int) Math.round(this.cam.getScreenY(Settings.getScoreFirstRow())); //Settings.getCamFirstRow();
            int w, w2;
            int h;
            if (left) {
                int ncolscam = Settings.getnColsCam();
                x1 = (int) (firstDrawCol * Settings.getColWidth()); // (int) Math.round(this.cam.getScreenX(firstDrawCol));//Settings.getCamFirstCol(this.isUseScreenKeyboardRight());
                y1 = 0; //(int) Math.round(this.cam.getScreenY(Settings.getScoreFirstRow())); //Settings.getCamFirstRow();
                w = (int) Math.ceil(this.cam.getWidth());//(int) this.getWidth();
                h = (int) Math.ceil(nKeys * Settings.getRowHeight() * Settings.getnRowsSquare());
                firstColToDraw = firstDrawCol; // (int) Math.max(0,getCurrentCol()-Settings.getnColsCam());
                int lastColToDraw = lastDrawCol; // getCurrentCol();
                if (Settings.isFitAnacrusis() && Settings.isHasAnacrusis() && firstColToDraw == 0) {
                    int extraCols = Settings.getnBeatsMeasure() * Settings.getnColsBeat();
                    lastColToDraw = Math.min(lastColToDraw + extraCols, nCols);
                    lastDrawCol = lastColToDraw;
                    if (lastColToDraw - firstColToDraw > 0) {
                        this.printFitActive = true;
                        this.printFitScaleX = (double) ncolscam / (lastColToDraw - firstColToDraw);
                        // Mateixos x1/x2 que el bloc de línies en screen-space de draw()
                        // i de MyChordSymbolLine/MyLyrics, per quedar alineats.
                        this.printFitX1 = (int) Math.round(this.cam.getScreenX(0));
                        this.printFitX2 = (int) Math.round(firstColToDraw * Settings.getColWidth());
                    }
                }
                x2 = (int) Math.round(firstColToDraw * Settings.getColWidth());
                w2 = (int) Math.ceil((lastColToDraw - firstColToDraw) * Settings.getColWidth());
            } else {
                int ncolscam = Settings.getnColsCam();
                int firstCamColIn = Math.max(0, -Settings.getnColsCam() + getCurrentCol());
                int actualWidthInCols = Settings.getnColsCam() - firstCamColIn;
                x1 = (int) (firstDrawCol * Settings.getColWidth());//Settings.getCamFirstCol(this.isUseScreenKeyboardRight());
                y1 = 0; // (int) Math.round(this.cam.getScreenY(Settings.getScoreFirstRow())); //Settings.getCamFirstRow();
                w = (int) Math.ceil(actualWidthInCols * Settings.getColWidth());//(int) this.getWidth();
                h = (int) Math.ceil(nKeys * Settings.getRowHeight() * Settings.getnRowsSquare());
                firstColToDraw = firstDrawCol; // (int) Math.max(0,getCurrentCol()-Settings.getnColsCam());
                int lastColToDraw = lastDrawCol; // getCurrentCol();
                x2 = (int) (firstColToDraw * Settings.getColWidth());
                w2 = (int) ((lastColToDraw - firstColToDraw) * Settings.getColWidth());
                Utilities.printOutWithPriority(false, "MyGridScore::drawCurrentCamInOffscreen(): left = " + left + ", firstInCamx,colsWidth,first,last = "
                        + firstCamColIn + "," + actualWidthInCols + "," + firstDrawCol + "," + lastDrawCol);
            }

            Utilities.printOutWithPriority(false, "MyGridScore::drawCurrentCamInOffscreen(): left = " + left + ", x1,y1,w,h = "
                    + x1 + "," + y1 + "," + w + "," + h);

//            Graphics2D g = offscreenGraphics;
//            Stroke old = g.getStroke();
//            g.setStroke(new BasicStroke((float) 7));
//            g.setColor(Color.RED);
//            //g.drawRect(x1,y1,w,h);
//            g.setStroke(old);
//            // if (true) return;

            //------------------------------------------
            int col = lastDrawCol;
            if ((col % Settings.getnColsBeat()) == 0) {
                //System.out.println("MyGridScore::draw: "+col+" acabo de pintar tots els grids.");
                drawBeatLine(col, g);
                //System.out.println("MyGridScore::draw: "+col+" ara he pintat beat line.");
            }
            if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
                drawMeasureLine(col, g);
            }
            for (col = lastDrawCol - 1; col >= firstDrawCol; col--) {
//        for (int col = firstDrawCol; col < this.getCurrentCol() && col < this.nCols; col++) {
                for (int row = 0; row < nKeys; row++) {
                    this.drawSquare(row, col, g);
                }
            }
            for (col = lastDrawCol - 1; col >= firstDrawCol; col--) {
                if ((col % Settings.getnColsBeat()) == 0) {
                    //System.out.println("MyGridScore::draw: "+col+" acabo de pintar tots els grids.");
                    drawBeatLine(col, g);
                    //System.out.println("MyGridScore::draw: "+col+" ara he pintat beat line.");
                }
                if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
                    drawMeasureLine(col, g);
                }
            }
            col = nCols;
            if ((col % (Settings.getnColsBeat() * getNumBeatsMeasure())) == 0) {
                drawMeasureLine(col, g);
            }
            //setLastColDrawn(lastDrawCol-1);
            Utilities.printOutWithPriority(false, "MyGridScore::drawCurrentCamInOffscreen first, last = " + firstDrawCol + ", " + (lastDrawCol - 1) + ", countDrawFull = " + countDrawFull++);
    }

    public int count2 = 1;

    public static boolean once = true;

    public void drawSquare(int row, int col, Graphics2D g) {
        if (once) {
            if (Settings.SHOW_DRAW_HIERARCHY) {
                Utilities.printOutWithPriority(false, "MyGridScore::drawSquare()");
            }
            Utilities.printOutWithPriority(false, "MyGridScore::drawSquare(): (row,col) = ("
                    + row + "," + col + ")");
        }
        once = false;
//        if (scoreRow == 0 && scoreCol >= 0 && scoreCol < 4) {
//            System.out.println("MyGridSquare::draw grid[" + scoreRow + "][" + scoreCol + "] = " + this.midi + " (" + isSqVisible() + ") "
//                    + this.controller.getAllPurposeScore().getCurrentCol());
//        }
        int screenX;
        int screenY;
        int nextScreenX;
        if (this.controller.isPrinting()){
            screenX = (int) Math.round(this.getPrintScreenX(col));
            nextScreenX = (int) Math.round(this.getPrintScreenX(col + Settings.getnColsSquare()));
            screenY = (int) Math.round(this.getScreenY(row * Settings.getnRowsSquare()));
        } else {
            screenX = (int) Math.round(this.getOffScreenScreenX(col));
            nextScreenX = (int) Math.round(this.getOffScreenScreenX(col + Settings.getnColsSquare()));
            screenY = (int) Math.round(this.getOffScreenScreenY(row * Settings.getnRowsSquare()));
        }
        // this.width = Settings.getColWidth() * nCols;
        //double h = this.height;
        // Amplada exacta fins a l'inici de la columna següent. Amb amplades de
        // columna fraccionàries, Math.ceil feia que cada quadrat trepitgés el
        // primer píxel del següent; com que les columnes es dibuixen en ordre
        // descendent, la vora esquerra de cada nota quedava pintada amb el color
        // de la nota anterior i les notes contigües es veien enganxades.
        int wdth = Math.max(1, nextScreenX - screenX);
        int hght = (int) Math.ceil(Settings.getSquareHeight());
        //System.out.println("MyGridSquare::Draw: hght = "+(int) hght);

        //int keyId = row/Settings.getnRowsSquare();
        int midi = ToneRange.keyIdToMidi(row);

        MyGridSquare sq = this.grid[row + BUFFER][col];
        Color color;
        if (sq != null) {
            sq.updateState();
        }
        // Una cel·la sense nota visible pren el fons de la vista d'ara (pentagrama
        // o plantilla), no el que tenia la cel·la quan es va crear: les que es
        // creen després d'un canvi de vista no passen per updateStripsNKeyboard i
        // es quedaven amb el fons de l'altra vista.
        // Separació entre notes consecutives (substitueix la ratlla vertical de davant del
        // nom): si la cel·la següent d'aquesta fila és l'inici d'una altra nota, aquesta
        // es dibuixa un píxel més curta i hi queda el fons, de manera que es veu on acaba.
        boolean gapAfter = false;
        if (sq != null && sq.isSqVisible()) {
            int nc = col + Settings.getnColsSquare();
            MyGridSquare nx = (nc < this.grid[row + BUFFER].length) ? this.grid[row + BUFFER][nc] : null;
            if (nx != null) {
                nx.updateState();
                gapAfter = nx.isSqVisible() && !nx.isSq_is_linked();
            }
        }
        // Al PDF la imatge es redueix en incrustar-la: amb un sol píxel la separació quedaria
        // difuminada, o sigui que n'hi ha dos.
        int gapPx = DrawKit.isModePdf() ? DrawKit.separacioDeNotaPdf() : 1;
        int wNota = gapAfter ? Math.max(1, wdth - gapPx) : wdth;
        if (sq != null && sq.isSqVisible()) {
            color = sq.getColor();
        } else {
            if (this.usePentagramaStrips) {
                color = DrawKit.aparencaDePauta(midi);
            } else {
                color = DrawKit.aparencaDelPatro(midi, choice.getChoiceListAt(col));
            }
        }

//        g.setColor(color.GREEN);
//        g.fillRect((int) screenX, (int) screenY, (int) wdth, (int) hght);
//        if (true) return;
        if (gapAfter) {
            // Fons de la vista a tota la cel·la; la nota hi va a sobre, un píxel més curta.
            Color fons = this.usePentagramaStrips
                    ? DrawKit.aparencaDePauta(midi)
                    : DrawKit.aparencaDelPatro(midi, choice.getChoiceListAt(col));
            DrawKit.casella(g, screenX, screenY, wdth, hght, fons);
        }
        DrawKit.casella(g, screenX, screenY, wNota, hght, color);

        if (sq != null) {
            sq.updateState();
            if (sq.isSqVisible()) {
//                // DEPRECATED: X sobre notes mutades
//                if (!sq.isSqAudible() && Settings.isShowMutted()) {
//                    g.setColor(ColorSets.getGridSquareFontColor(midi));
//                    g.drawString("X", (int) screenX, (int) (screenY + hght));
//                }
                if (!sq.isSq_is_linked()) {
                    boolean hasDrumsNote = sq.getPoliNotes().stream()
                            .anyMatch(n -> n.isVisible() && n.getChannel() == 9);
                    boolean isFirstInTremoloGroup = true;
                    if (this.controller.isTremoloActive()) {
                        int curCh = this.controller.getMixer().getCurrentChannelOfCurrentTrack();
                        int curTr = this.controller.getMixer().getCurrentTrackId();
                        final int fCh = curCh, fTr = curTr;
                        java.util.Optional<SubSquare> curNote = sq.getPoliNotes().stream()
                            .filter(n -> n.getChannel() == fCh && n.getTrack() == fTr)
                            .findFirst();
                        if (curNote.isPresent()) {
                            isFirstInTremoloGroup = curNote.get().isFirstSquareOfNote();
                        }
                    }
                    String name;
                    if (isFirstInTremoloGroup) {
                        if (this.noteDisplayMode != NOTE_DISPLAY_HIDE && !hasDrumsNote) {
                            name = this.getNoteLabel(midi);
                        } else {
                            name = "✔";
                        }
                    } else {
                        name = null;
                    }

                    DrawKit.casella(g, screenX, screenY, wNota, hght, sq.getColor());

                    if (name != null) {
                        int wTotal = 0;
                        if (DrawKit.isModePdf()) {
                            // Al PDF el nom és més gros: cal saber quant fa tota la nota (cel·les enllaçades).
                            int cells = 1;
                            int step = Settings.getnColsSquare();
                            int nc2 = col + step;
                            while (nc2 < this.grid[row + BUFFER].length) {
                                MyGridSquare q2 = this.grid[row + BUFFER][nc2];
                                if (q2 == null) break;
                                q2.updateState();
                                if (!(q2.isSqVisible() && q2.isSq_is_linked())) break;
                                cells++;
                                nc2 += step;
                            }
                            wTotal = cells * wdth;
                        }
                        DrawKit.nomDeNota(g, name, screenX, screenY, wdth, hght, midi, wTotal);
                    }
                    // Ja no es dibuixa la ratlla vertical de davant (DrawKit.voraDeNota, que es
                    // conserva): les notes consecutives se separen amb el píxel de menys de dalt.

                }
                if (sq.isSqDotted() && !sq.isSq_is_linked()) {
                    boolean hasDrumsNoteDot = sq.getPoliNotes().stream()
                            .anyMatch(n -> n.isVisible() && n.getChannel() == 9);
                    String dotName;
                    if (this.noteDisplayMode != NOTE_DISPLAY_HIDE && !hasDrumsNoteDot) {
                        dotName = this.getNoteLabel(midi);
                    } else {
                        dotName = "✔";
                    }
                    DrawKit.notaPuntejada(g, screenX, screenY, hght, dotName,
                            (int) (screenX + width / 3));
                }
            }
        }
        DrawKit.separadorDeFila(g, screenX, screenX + wdth, screenY);
    }

    
    /**
     * [CA] NO redibuixa cap element individual: només copia (blit) la porció
     * visible del buffer offscreen (ja renderitzat per {@code drawFullGridinOffscreen()}
     * o {@code drawCurrentCamInOffscreen()}) a la pantalla, segons la posició de
     * la càmera.
     * <p>
     * [EN] Does NOT redraw any individual element: it only copies (blits) the
     * visible portion of the offscreen buffer (already rendered by
     * {@code drawFullGridinOffscreen()} or {@code drawCurrentCamInOffscreen()}) to
     * the screen, according to the camera position.
     *
     * @param g [CA] context gràfic de pantalla / [EN] screen graphics context
     */
    @Override
    public void draw(Graphics2D g) {
        if (this.controller.isPrinting()){
            drawCurrentCam(g);
            this.controller.setPrinting(false);
            return;
        }
        if (Settings.SHOW_DRAW_HIERARCHY) {
            Utilities.printOutWithPriority(false, "MyGridScore::draw: drawing " + this.getClass());
        }
        Utilities.printOutWithPriority(false, "MyGridScore::draw: drawing " + this.getClass());
        this.once = true;
        MySlide.once = true;

        if (this.getOffscreenImage() != null) {
            // La finestra la decideix la càmera, amb la posició fraccionària del
            // play: la graella, els acords i la lletra llisquen junts i a
            // velocitat constant, i amb escala 1 la còpia és 1:1 (text nítid).
            MyCamera.ViewWindow view = this.cam.getViewWindow();
            int y1 = (int) Math.round(this.cam.getScreenY(Settings.getScoreFirstRow()));
            int h = (int) Math.ceil(nKeys * Settings.getRowHeight() * Settings.getnRowsSquare());

            view.blit(g, this.getOffscreenImage(), y1, h);

            // Línies de beat i compàs en screen-space, amb la mateixa finestra.
            int numCols = Math.min(this.getnCols(), view.fiVisible());
            boolean[] isBeat    = new boolean[numCols + 1];
            boolean[] isMeasure = new boolean[numCols + 1];
            computeBeatMeasureLines(numCols + 1, isBeat, isMeasure);
            view.drawBeatAndMeasureLines(g, isBeat, isMeasure, y1 + 1, y1 + h - 2, y1, h);
            if (LINIES_AL_FONS) {
                repintaNotesSobreLesBarres(g, view, isBeat, isMeasure, y1, h);
            }

            // Doble barra al stopCol. Només es dibuixa si el marcador és vigent:
            // es recalcula en reproduir i en desar, i qualsevol edició el caduca.
            int stopC = this.controller.getAllPurposeScore().getStopCol();
            if (stopC > 0 && this.controller.getAllPurposeScore().isStopMarkerValid()) {
                view.drawStopBar(g, stopC, y1, y1 + h, y1, h);
            }
        }
    }

    /**
     * [CA] PROVA TEMPORAL (21-11-26): barres de temps i de compàs al fons. Posa-ho a
     * {@code false} (o treu aquest mètode, la constant i la crida de {@link #draw}) per tornar
     * a les barres per damunt de les notes.
     * <p>
     * [EN] TEMPORARY TRIAL: beat and measure lines behind the notes. Set to {@code false} (or
     * remove this method, the constant and the call in {@link #draw}) to put them back on top.
     */
    public static final boolean LINIES_AL_FONS = true;

    /**
     * [CA] Estat de la cel·la {@code (row, col)} per a qui dibuixa barres per damunt de la
     * graella (el PDF): 0 = sense nota visible, 1 = hi comença una nota, 2 = hi continua una nota.
     * <p>
     * [EN] State of cell {@code (row, col)} for whoever draws lines over the grid (the PDF):
     * 0 = no visible note, 1 = a note starts, 2 = a note continues.
     */
    public int noteStateAt(int row, int col) {
        if (row < 0 || row >= nKeys || col < 0 || col >= this.nCols) return 0;
        MyGridSquare sq = this.grid[row + BUFFER][col];
        if (sq == null || !sq.isSqVisible()) return 0;
        return sq.isSq_is_linked() ? 2 : 1;
    }

    /** [CA] Y (en píxels de l'offscreen) del cim de la fila {@code row}. / [EN] Offscreen Y of a row's top. */
    public int rowTopPx(int row) {
        return (int) Math.round(this.getOffScreenScreenY(row * Settings.getnRowsSquare()));
    }

    /** [CA] Alçada d'una cel·la en píxels de l'offscreen. / [EN] Cell height in offscreen pixels. */
    public int cellHeightPx() {
        return (int) Math.ceil(Settings.getSquareHeight());
    }

    /**
     * [CA] Les barres es dibuixen a la pantalla, damunt de la còpia de l'offscreen; aquí es
     * torna a copiar de l'offscreen, només allà on hi ha nota, la porció que la barra havia
     * tapat: una nota que travessa una barra (cel·la enllaçada) o que hi comença la tapa.
     * <p>
     * [EN] The lines are drawn on screen over the offscreen copy; here the part of the
     * offscreen where a note sits is copied again, covering the line.
     */
    private void repintaNotesSobreLesBarres(Graphics2D g, MyCamera.ViewWindow view,
            boolean[] isBeat, boolean[] isMeasure, int y1, int h) {
        BufferedImage img = this.getOffscreenImage();
        if (img == null) return;
        double colW = Settings.getColWidth();
        int from = Math.max(0, (int) Math.floor(view.startCol) - 1);
        int to = Math.min(isBeat.length - 1, (int) Math.ceil(view.startCol + view.spanCols) + 1);
        int hght = (int) Math.ceil(Settings.getSquareHeight());
        int nRowsSq = Settings.getnRowsSquare();
        for (int col = from; col <= to && col < this.nCols; col++) {
            if (!isBeat[col] && !isMeasure[col]) continue;
            int sx = (int) Math.round(view.screenX((int) Math.floor(col * colW)));
            for (int row = 0; row < nKeys; row++) {
                MyGridSquare sq = this.grid[row + BUFFER][col];
                if (sq == null || !sq.isSqVisible()) continue;
                int sy = (int) Math.round(this.getOffScreenScreenY(row * nRowsSq));
                // Nota que continua: cobreix els dos costats de la barra; si hi comença, només la dreta.
                // La barra cau just a la vora esquerra d'una nota que hi comença: pel costat
                // esquerre queda fora de la nota i s'ha de deixar veure, o la barra
                // semblaria trencada. Només es tapa el costat esquerre si hi ha una altra nota
                // just abans (aleshores hi ha el píxel de separació) o si la nota continua.
                MyGridSquare prev = col > 0 ? this.grid[row + BUFFER][col - 1] : null;
                boolean both = sq.isSq_is_linked() || (prev != null && prev.isSqVisible());
                // La nota es dibuixa a l'offscreen a round(x) i la barra a floor(x): amb amplades
                // de columna fraccionàries difereixen en un píxel. Repintar des de la barra
                // posava un píxel de fons (blanc) abans de la nota; s'ha de repintar des d'on
                // la nota comença de veritat.
                int nx = (int) Math.round(view.screenX((int) Math.round(this.getOffScreenScreenX(col))));
                int rx = both ? nx - 2 : nx;
                int rw = both ? 5 : 3;
                view.blitPart(g, img, y1, h, rx, y1 + sy, rw, hght);
            }
        }
    }

    /**
     * Given an absolute Y position in the screen, it returns its corresponding
     * row in the score.
     *
     * @param screenY [CA] coordenada Y en píxels / [EN] Y coordinate in pixels
     * @return [CA] fila de partitura corresponent / [EN] matching score row
     */
    public int getRow(double screenY) {
        double cspy = cam.getScreenPosY();
        double rowH = Settings.getRowHeight();
        int row = (int) ((screenY - cspy) / rowH);
        int sr = getScoreRow(row) / Settings.getnRowsSquare();
        return sr;
    }

    /**
     * Given an absolute X position in the screen, it return its corresponding
     * column in the score.
     *
     * @param screenX [CA] coordenada X en píxels / [EN] X coordinate in pixels
     * @return [CA] columna de partitura corresponent / [EN] matching score column
     */
    @Override
    public int getCol(double screenX) {
        // Quan fit+anacrusis comprimeix la primera pàgina (keyboard esquerre),
        // la relació píxel→columna és diferent de colWidth estàndard.
        // Amb la compressió, la inversa la fa la mateixa finestra que dibuixa
        // (també mentre l'escala es relaxa al primer compàs del play).
        if (!isUseScreenKeyboardRight() && Settings.isFitAnacrusis() && Settings.isHasAnacrusis()) {
            MyCamera.ViewWindow view = cam.getViewWindow();
            if (view.isScaled()) {
                int col = (int) Math.floor(view.screenXToCol(screenX));
                return Math.max(0, Math.min(col, nCols - 1));
            }
        }
        int col = (int) ((screenX - cam.getScreenPosX()) / Settings.getColWidth());
        return getScoreCol(col);
    }

    /**
     * Given an absolute position in the screen (screenX,screenY), if this
     * position hits a grid square, it sets which row and which column has been
     * hit, and returns the row (else -1). This method should be invoked before
     * whichCol().
     *
     * @param screenX [CA] coordenada X en píxels / [EN] X coordinate in pixels
     * @param screenY [CA] coordenada Y en píxels / [EN] Y coordinate in pixels
     * @return [CA] fila sota el punt, o -1 si és fora de la càmera / [EN] row under the point, or -1 if outside the camera
     */
    public int whichRow(double screenX, double screenY) {
        if (cam.contains(screenX, screenY)) {
            int c = getCol(screenX);
            int r = getRow(screenY);
            // Guard against values that fall outside the grid array bounds
            if (c < 0 || c >= getNumCols() || r < 0 || r >= getnKeys()) {
                this.whichRow = -1;
                this.whichCol = -1;
                return -1;
            }
            this.whichCol = c;
            this.whichRow = r;
            return this.whichRow;
        }
        this.whichRow = -1;
        this.whichCol = -1;
        return -1;
    }

    /**
     * Returns the column selected in the previous call to whichRow() (-1,
     * none).
     *
     * @return [CA] columna calculada per l'últim whichRow, o -1 / [EN] column computed by the last whichRow, or -1
     */
    public int whichCol() {
        if (this.whichRow != -1) {
            return whichCol;
        }
        return -1;
    }

//    /**
//     * Toggles the grid square at the given score row and column. Deprecated.
//     *
//     * @param row
//     * @param col
//     */
//    public boolean toggle(int row, int col) {
//        boolean added = this.grid[row][col].toggle();
//        if (col + 1 > this.controller.getAllPurposeScore().getLastColWritten()) {
//            this.controller.getAllPurposeScore().setLastColWritten(col + 1);
//        }
//        return added;
//    }
//
    /**
     * Check wether the corresponding square is on.
     *
     * @param row [CA] fila de partitura / [EN] score row
     * @param col [CA] columna de partitura / [EN] score column
     * @return [CA] cert si la cel·la existeix i és visible / [EN] true if the cell exists and is visible
     */
    public boolean isNotNullAndVisible(int row, int col) {
        if (this.grid[row + BUFFER][col] == null) {
            return false;
        }
        return this.grid[row + BUFFER][col].isSqVisible();
    }

    public void setUseScreenKeyboardRight(boolean useScreenKeyboardRight) {
        this.useScreenKeyboardRight = useScreenKeyboardRight;
    }

    public final boolean isUseScreenKeyboardRight() {
        return useScreenKeyboardRight;
    }

    /**
     * [CA] Retorna la cel·la de la graella a la fila i la columna indicades.
     * La fila és un índex de tecla: internament s'hi suma {@code BUFFER}.
     * <p>
     * [EN] Returns the grid cell at the given row and column. The row is a key
     * index: {@code BUFFER} is added internally.
     *
     * @param key [CA] índex de tecla (fila) / [EN] key index (row)
     * @param col [CA] columna de partitura / [EN] score column
     * @return [CA] la cel·la, o null si és buida / [EN] the cell, or null if empty
     */
    public MyGridSquare getGridSquare(int key, int col) {
        return this.grid[key + BUFFER][col];
    }

    ///**
     //* getter.
     //*
     //* @return
     //*/
//    public MyXiloKeyboard getKeyboard() {
//        return keyboard;
//    }
//    /**
//     * It "plays" the correspondig grid square (see MyGridSquare).
//     * 
//     * @param row
//     * @param col 
//     */
//    public void play(int row, int col) {
//        this.grid[row][col].play();
//    }
//
    /**
     * It "stops" the correspondig grid square (see MyGridSquare).
     *
     * @param row [CA] fila de partitura / [EN] score row
     * @param col [CA] columna de partitura / [EN] score column
     */
    public void stop(int row, int col) {
        this.grid[row + BUFFER][col].stop();
    }

    /**
     * Stops all the grid squares of the grid.
     */
    public void stopAll() {
        for (int row = 0; row < nKeys; row++) {
            for (int col = 0; col < nCols; col++) {
                if (this.grid[row + BUFFER][col] != null) {
                    this.grid[row + BUFFER][col].stop();
                }
            }
        }
    }

    /**
     * Draws a measure line at the indicated column.
     *
     * @param col [CA] columna de partitura / [EN] score column
     * @param g [CA] context gràfic on dibuixar / [EN] graphics context to draw on
     */
    private void drawMeasureLine(int col, Graphics2D g) {
        int camX1;
        int camY1;
        if (this.controller.isPrinting()){
            camX1 = (int) Math.floor(getPrintScreenX(col));
            camY1 = (int) Math.round(getScreenY(0));
        } else {
            camX1 = (int) Math.floor(getOffScreenScreenX(col));
            camY1 = (int) Math.round(getOffScreenScreenY(0));
        }
        int camY2 = camY1 + (int) (nRows * Settings.getRowHeight());
        DrawKit.barraDeCompas(g, camX1, camY1 + 1, camY2 - 2);
    }

    /**
     * Draws a beat line at the indicated column.
     *
     * @param col [CA] columna de partitura / [EN] score column
     * @param g [CA] context gràfic on dibuixar / [EN] graphics context to draw on
     */
    private void drawBeatLine(int col, Graphics2D g) {
        int camX1;
        int camY1;
        if (this.controller.isPrinting()){
            camX1 = (int) Math.floor(getPrintScreenX(col));
            camY1 = (int) Math.round(getScreenY(0));
        } else {
            camX1 = (int) Math.floor(getOffScreenScreenX(col));
            camY1 = (int) Math.round(getOffScreenScreenY(0));
        }
        int camY2 = camY1 + (int) (nRows * Settings.getRowHeight());
        DrawKit.barraDeTemps(g, camX1, camY1 + 1, camY2 - 2);
    }

    /**
     * [CA] Transposa la partitura {@code step} semitons. A més de moure les
     * notes, <b>desplaça també la tonalitat</b> ({@code midiKey}, normalitzada
     * dins el rang), <b>totes les marques de to del changeMap</b>, la línia
     * d'acords, els acords de fons i el {@code choice}; i garanteix que hi hagi
     * entrada a la columna 0 amb el {@code scaleMode} actual. Si s'estava
     * reproduint, atura i reprèn la reproducció.
     * <p>
     * [EN] Transposes the score by {@code step} semitones. Besides moving the
     * notes it <b>also shifts the key</b> ({@code midiKey}, normalised into
     * range), <b>every key mark in the changeMap</b>, the chord line, the
     * background chords and the {@code choice}; and it makes sure column 0 has
     * an entry with the current {@code scaleMode}. If playback was running, it
     * stops and resumes it.
     *
     * @param step [CA] semitons (positiu = amunt) / [EN] semitones (positive = up)
     */
    public void transpose(int step) {
        boolean playing = this.cam.isPlaying();
        if (playing) {
            this.cam.stop();
            this.controller.getKeyboard().stopAll();
            this.stopAll();
        }
        this.subComponents.clear();
        int totalRows = nKeys + 2 * BUFFER;
        MyGridSquare[][] newgrid = new MyGridSquare[totalRows][nCols];
        for (int iRow = 0; iRow < totalRows; iRow++) {
            for (int col = 0; col < nCols; col++) {
                newgrid[iRow][col] = null;
            }
        }
        // iRow = índex intern (0..totalRows-1); fila visual = iRow - BUFFER
        for (int iRow = 0; iRow < totalRows; iRow++) {
            int iRowDest = iRow - step;
            if (iRowDest >= 0 && iRowDest < totalRows) {
                for (int col = 0; col < nCols; col++) {
                    MyGridSquare sq = grid[iRow][col];
                    if (sq != null) {
                        int visualRowDest = iRowDest - BUFFER;
                        newgrid[iRowDest][col] = new MyGridSquare(
                                col, visualRowDest, sq.nCols, sq.nRows, sq.parent, controller, this, this.cam);
                        newgrid[iRowDest][col].transposedSquare(sq, visualRowDest, col);
                        this.add(newgrid[iRowDest][col]);
                    }
                }
            }
        }
        this.midiKey = this.midiKey + step;
        while (midiKey > ToneRange.getHighestMidi()) {
            midiKey -= 12;
        }
        while (midiKey < ToneRange.getLowestMidi()) {
            midiKey += 12;
        }
        // Transposa les marques de tonalitat registrades al changeMap
        for (ScoreChange sc : changeMap.values()) {
            if (sc.midiKey != null) {
                sc.midiKey = sc.midiKey + step;
                while (sc.midiKey > ToneRange.getHighestMidi()) sc.midiKey -= 12;
                while (sc.midiKey < ToneRange.getLowestMidi()) sc.midiKey += 12;
            }
        }
        // Garanteix que col-0 del changeMap reflecteix la tonalitat base transposada.
        // applyChangesAt llegeix sempre un valor d'aquí i tornaria al default si no hi ha entrada.
        // scaleMode sempre s'actualitza (no null-check) perquè getNextKey/getPrevKey el canvien
        // abans de cridar transpose(), i applyChangesAt el llegiria del changeMap sobreescrivint-lo.
        ScoreChange sc0 = changeMap.computeIfAbsent(0, k -> new ScoreChange());
        if (sc0.midiKey == null)   sc0.midiKey   = this.midiKey;
        sc0.scaleMode = this.scaleMode;
        this.grid = newgrid;
        this.transposeChordSymbolLine(step);
        this.transposeBackgroundChordLine(step);
        this.background.transposeCurrentChord(step);
        this.choice.transposeChoice(step);
        this.updateStripsNKeyboard(usePentagramaStrips);
        if (playing) {
            this.controller.play();
        }
    }

    /**
     * Transpose the chord symbol line by step.
     *
     * @param step [CA] semitons (positiu = amunt) / [EN] semitones (positive = up)
     */
    public void transposeChordSymbolLine(int step) {
        for (int i : chordSymbolLine.keySet()) {
            Chord ch = chordSymbolLine.get(i);
            ch = ch.transpose(step);
            chordSymbolLine.put(i, ch);
        }
    }

    /**
     * Transpose the background chord line by step.
     *
     * @param step [CA] semitons (positiu = amunt) / [EN] semitones (positive = up)
     */
    public void transposeBackgroundChordLine(int step) {
        for (int i : backgroundChordLine.keySet()) {
            Chord ch = backgroundChordLine.get(i);
            ch = ch.transpose(step);
            backgroundChordLine.put(i, ch);
        }
    }

    /**
     * getter.
     *
     * @return [CA] el reproductor d'acords de fons / [EN] the background chord player
     */
    public BackgroundChordPlayer getBackgroundChordPlayer() {
        return background;
    }

    /**
     * getter.
     *
     * @return [CA] beats per compàs / [EN] beats per measure
     */
    public int getNumBeatsMeasure() {
        return numBeatsMeasure;
    }

    public String params2TimeSignature(){
        int denominator = this.beatFigure;
        int numerator = this.numBeatsMeasure;
        if (denominator == 8){
            numerator *= 3;
        }
        return numerator+"/"+denominator;
    }
    
    public void timeSignature2Params(String timeSignature){
        timeSignature = timeSignature.trim();
        String[] parts = timeSignature.split(("/"));
        int numerator = Integer.parseInt(parts[0].trim());
        int denominator = Integer.parseInt(parts[1].trim());
        if (denominator == 8) numerator /=3;
        this.setNumBeatsMeasure(numerator);
        this.setBeatFigure(denominator);
        Settings.updateNColsBeat();
    }


    /**
     * setter.
     *
     * @param numBM [CA] beats per compàs / [EN] beats per measure
     */
    public final void setNumBeatsMeasure(int numBM) {
        numBeatsMeasure = numBM;
        //Settings.setnBeatsMeasure(numBM);
    }

    /**
     * Desa els valors de timing de base (col 0) usats per computeBeatMeasureLines.
     * S'ha de cridar quan s'inicialitza la partitura o quan es fa clearScore,
     * però NO des d'applyChangesAt (que modifica Settings per a la reproducció).
     */
    public void freezeBaseTimingParams() {
        // Comença amb els valors actuals de Settings/score
        int nColsBeat     = Settings.getnColsBeat();
        int nBeatsMeasure = this.numBeatsMeasure;
        int beatFig       = this.beatFigure;
        // Si hi ha un canvi a la col 0, aplica'l sobre la base.
        // Fallback: en fitxers MIDI estàndard el 0x58 pot caure a tsCol > 0 (anacrusa
        // o primer tick no nul). En aquest cas, changeMap.get(0) és null però el primer
        // SC del changeMap conté els paràmetres de compàs que cal usar com a base.
        ScoreChange sc0 = changeMap.get(0);
        if (sc0 == null || (sc0.nColsBeat == null && sc0.nBeatsMeasure == null && sc0.beatFigure == null)) {
            for (ScoreChange sc : changeMap.values()) {
                if (sc.nBeatsMeasure != null || sc.nColsBeat != null || sc.beatFigure != null) {
                    sc0 = sc;
                    break;
                }
            }
        }
        boolean nColsBeatExplicit = false;
        if (sc0 != null) {
            if (sc0.nColsBeat     != null) { nColsBeat = sc0.nColsBeat; nColsBeatExplicit = true; }
            if (sc0.nBeatsMeasure != null) nBeatsMeasure = sc0.nBeatsMeasure;
            if (sc0.beatFigure    != null) beatFig       = sc0.beatFigure;
        }
        this.baseNBeatsMeasure = nBeatsMeasure;
        this.baseBeatFigure    = beatFig;
        // Actualitza Settings i la càmera perquè el layout (colWidth, nColsCam)
        // reflecteixi sempre el compàs base, no el compàs del playbar actual.
        // Si sc0 té nColsQuarter explícit, l'aplica a Settings abans d'updateNColsBeat
        // per evitar usar el nColsQuarter del fitxer anterior (bug de re-càrrega).
        if (sc0 != null && sc0.nColsQuarter != null) Settings.setnColsQuarter(sc0.nColsQuarter);
        Settings.setnBeatsMeasure(nBeatsMeasure);
        Settings.setBeatFigure(beatFig);
        Settings.updateNColsBeat();
        // baseNColsBeat: si era explícit al sc0, usa'l; sinó, usa el valor actualitzat.
        this.baseNColsBeat = nColsBeatExplicit ? nColsBeat : Settings.getnColsBeat();
        if (cam != null) {
            int firstColToDraw = Math.max(0, getCurrentCol() - cam.getnCols());
            cam.setnCols(Settings.getnColsCam());
            setCurrentCol(firstColToDraw + cam.getnCols());
            this.fixedColsPerPage = getNumColsPage();
        }
    }

    public int getBaseNBeatsMeasure() { return baseNBeatsMeasure; }
    public int getBaseNColsBeat()     { return baseNColsBeat; }
    public int getBaseBeatFigure()    { return (baseBeatFigure > 0) ? baseBeatFigure : beatFigure; }

    public int getBaseColsPerMeasure() {
        int colsBeat     = (baseNColsBeat     > 0) ? baseNColsBeat     : Settings.getnColsBeat();
        int beatsMeasure = (baseNBeatsMeasure > 0) ? baseNBeatsMeasure : numBeatsMeasure;
        int cols = colsBeat * beatsMeasure;
        return cols > 0 ? cols : 1;
    }

    public int getNColsBuffer() { return nColsBuffer > 0 ? nColsBuffer : nCols; }

    public void setNColsBuffer(int n) {
        this.nColsBuffer = Math.max(1, Math.min(n, nCols));
    }

    public int getEndOfBuffer() { return getNColsBuffer() - 1; }

    public void resizeOffscreen(int newNColsBuffer) {
        newNColsBuffer = Math.min(newNColsBuffer, nCols);
        if (newNColsBuffer <= getNColsBuffer() || offscreenImage == null) return;
        synchronized (offscreenGraphics) {
            int oldW = offscreenImage.getWidth();
            int newW = (int) (newNColsBuffer * Settings.getColWidth());
            int h    = offscreenImage.getHeight();
            java.awt.image.BufferedImage newImg = new java.awt.image.BufferedImage(newW, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D newG = newImg.createGraphics();
            DrawKit.ampliaOffscreen(newG, offscreenImage, oldW, newW, h);
            int oldNCols = getNColsBuffer();
            nColsBuffer = newNColsBuffer;
            offscreenGraphics.dispose();
            offscreenImage = newImg;
            offscreenGraphics = newG;
            for (int col = oldNCols; col < nColsBuffer; col++) {
                for (int row = 0; row < nKeys; row++) {
                    drawSquare(row, col, offscreenGraphics);
                }
            }
        }
    }

    /**
     * Retorna el nombre de columnes per pàgina congelat en la inicialització.
     * Si encara no s'ha calculat, usa getNumColsPage() com a fallback.
     */
    public int getFixedColsPerPage() {
        return (fixedColsPerPage > 0) ? fixedColsPerPage : getNumColsPage();
    }

    /** Recalcula fixedColsPerPage amb la mida de pàgina actual. */
    public void refreshFixedColsPerPage() {
        fixedColsPerPage = getNumColsPage();
    }

//    /**
//     * Saves the current grid in a simple format (to be replaced).
//     * 
//     * @param output 
//     */
//    @Deprecated
//    public void save(PrintWriter output) {
//        output.println(nKeys);
//        output.println(nCols);
//        for (int row = 0; row < nKeys; row++) {
//            for (int col = 0; col < nCols; col++) {
//                if (this.grid[row][col].isSqVisible()) {
//                    if (this.grid[row][col].isSqAudible()) {
//                        output.print("2 ");
//                    } else {
//                        output.print("1 ");
//                    }
//                } else {
//                    output.print("0 ");
//                }
//            }
//            output.println();
//        }
//    }
//
//    /**
//     * Loads the grid score from a file (to be replaced).
//     * @param input
//     * @throws IOException 
//     */
//    @Deprecated
//    public void load(BufferedReader input) throws IOException {
//        String line = input.readLine();
//        int nrows = Integer.parseInt(line.trim());
//
//        line = input.readLine();
//        int ncols = Integer.parseInt(line.trim());
//
//        this.grid = new MyGridSquare[nrows][ncols];
//        for (int row = 0; row < nrows; row++) {
//            line = input.readLine();
//            String[] cols = line.split(" ");
//            for (int col = 0; col < ncols; col++) {
//                switch (cols[col].trim()) {
//                    case "1":
//                        this.grid[row][col] = new MyGridSquare(col, row, 1, 1, this, this.controller, this, cam);
//                        this.add(grid[row][col]);
//                        break;
//                    case "0":
//                        this.grid[row][col] = new MyGridSquare(col, row, 1, 1, this, this.controller, this, cam);
//                        this.add(grid[row][col]);
//                        break;
//                    case "2":
//                        this.grid[row][col] = new MyGridSquare(col, row, 1, 1, this, this.controller, this, cam);
//                        this.add(grid[row][col]);
//                        break;
//                    default:
//                        break;
//                }
//            }
//        }
//    }
//    
    //private static boolean once = true;
    /**
     * [CA] Toca les notes de la columna indicada. No fa res més enllà de
     * {@code stopCol}: és el que fa que la reproducció s'aturi al final de la
     * partitura.
     * <p>
     * [EN] Plays the notes at the given column. It does nothing beyond
     * {@code stopCol}: that is what makes playback stop at the end of the score.
     *
     * @param col [CA] columna de partitura / [EN] score column
     * @return [CA] cert si s'ha tocat alguna cosa a la columna / [EN] true if anything was played at the column
     */
    public boolean playScoreCol(int col) {
        Utilities.printOutWithPriority(false,"MyGridScore::playScoreCol(): col = "+col+" playBar = "+this.cam.getPlayBar());
        if (col >= 0 && col < this.getNumCols() && col < this.controller.getAllPurposeScore().getStopCol()) {
            if (Settings.isPlayAtBeat() && once) {
                once = false;
                System.out.println("MyGridScore::playScoreCol: playing at Beat is on");
            }
            this.keyboard.playAtBeat(20);
            this.checkNRunMidiMessage(col);
//            this.checkNShowMessage(col); // missatges interns MIDI, no es mostren a l'usuari
//            if (this.controller.getAllPurposeScore().getBackground().isBackgroundChordPlayerOn()) {
//                this.checkNPlayBackgroundChord(col);
//            }
            MyGridSquare gridSq;
            int nks = this.nKeys;
            for (int keyId = 0; keyId < nks; keyId++) {
                gridSq = this.getGridSquare(keyId, col);
//                if (!gridSq.isEmpty()) System.out.println("MyGridScore::playScoreCol: col = "+col);
                if (gridSq != null) {
                    gridSq.checkNPlay();
                } else {
                    this.keyboard.getKey(keyId).stopAllChannels();
                }
            }
            return true;
        }
        return false;
    }

    public void updateState(int row, int col) {
        this.grid[row + BUFFER][col].updateState();
    }

    /**
     * Checks if there is a midi message at the current col, and runs it.
     *
     * @param col [CA] columna de partitura / [EN] score column
     */
    public void checkNRunMidiMessage(int col) {
        if (SampleOrMidi.isMidi()) {
            ArrayList<MidiMessage> midis = this.midiMessages.get(col);
            if (midis != null) {
                for (MidiMessage mess : midis) {
                    SoundWithMidi.runMidiMessage(mess, this);
//                    System.out.println("Col="+col+" "+SoundWithMidi.showMidiMessageBytes(mess));
                }
            }
        }
    }

    /**
     * Checks if there is a message at the given column, and it shows it on the
     * status line.
     *
     * @param col [CA] columna de partitura / [EN] score column
     */
    public void checkNShowMessage(int col) {
        MyStatusLine statusLine = this.controller.getStatusLine();
        String mess = messages.get(col);
        if (mess != null) {
            // System.err.print(mess+"\n");
            statusLine.setRightText(mess);
        }
    }

    /**
     * Checks if there is a background chord in the given column, and it plays
     * it (or it stops the current background chord if the chord root is -2).
     *
     * @param col [CA] columna de partitura / [EN] score column
     */
    public void checkNPlayBackgroundChord(int col) {
        Chord chord = backgroundChordLine.get(col);
        if (chord != null) {
            if (chord.getRoot() == Settings.IS_STOP_CHORD) {
                this.background.stop();
            } else if (chord.getRoot() == Settings.END) {
                this.controller.stop();
                this.controller.getButtons().stopPlayButton();
            } else if (chord.getRoot() >= -11) {
                this.background.setNPlay(chord);
            }
        } else if (this.background.isPaused()) {
            this.background.play();
        }
    }

    /**
     * Retorna totes les SubSquare que pertanyen a la pista indicada.
     */
    public List<MyGridSquare.SubSquare> getNotesOfTrack(int trackId) {
        List<MyGridSquare.SubSquare> result = new ArrayList<>();
        for (int row = 0; row < this.nKeys; row++) {
            for (int col = 0; col < this.getnCols(); col++) {
                MyGridSquare sq = this.getGridSquare(row, col);
                if (sq != null) {
                    for (MyGridSquare.SubSquare sub : sq.getPoliNotes()) {
                        if (sub.getTrack() == trackId) {
                            result.add(sub);
                        }
                    }
                }
            }
        }
        return result;
    }

    ///**
     //* Elimina totes les notes de la pista especificada del gridScore.
     //*/
//    public void removeAllNotesOfTrack(int trackId) {
//        removeNotesOfList(getNotesOfTrack(trackId));
////        for (int row = 0; row < this.nKeys; row++) {
////            for (int col = 0; col < this.getnCols(); col++) {
////                MyGridSquare sq = this.getGridSquare(row, col);
////                LinkedList<MyGridSquare.SubSquare> toRemove = new LinkedList<>();
////                for (MyGridSquare.SubSquare sub : sq.getPoliNotes()) {
////                    if (sub.getTrack() == trackId) {
////                        toRemove.add(sub);
////                    }
////                }
////                if (!toRemove.isEmpty()) {
////                    sq.getPoliNotes().removeAll(toRemove);
////                    sq.updateState(); // Important per actualitzar l’aspecte
////                }
////            }
////        }
//    }
//
    public List<SubSquare> getNotesOfRegion(int row1, int col1, int row2, int col2) {
        List<SubSquare> notes = new ArrayList<>();
        int rMin = Math.min(row1, row2);
        int rMax = Math.max(row1, row2);
        int cMin = Math.min(col1, col2);
        int cMax = Math.max(col1, col2);

        for (int row = rMin; row <= rMax; row++) {
            for (int col = cMin; col <= cMax; col++) {
                if (grid[row + BUFFER][col] != null) {
                    notes.addAll(grid[row + BUFFER][col].getPoliNotes());
                }
            }
        }
        return notes;
    }

    public void removeNotesOfList(List<MyGridSquare.SubSquare> notesToRemove) {
        for (int row = 0; row < nKeys; row++) {
            for (int col = 0; col < getnCols(); col++) {
                MyGridSquare sq = getGridSquare(row, col);
                LinkedList<MyGridSquare.SubSquare> poli = sq.getPoliNotes();
                poli.removeIf(notesToRemove::contains);
                sq.updateState();
            }
        }
    }

    // Faalta provar, no conserva els mutted etc.
    public void pasteNotesFromList(List<MyGridSquare.SubSquare> notes, int baseRow, int baseCol) {
        for (MyGridSquare.SubSquare note : notes) {
            int relRow = note.getSquare().getScoreRow();  // assume that SubSquare knows onquin MyGridSquare vivia
            int relCol = note.getSquare().getScoreCol();
            int newRow = baseRow + relRow;
            int newCol = baseCol + relCol;
            if (isValidCell(newRow, newCol)) {
                MyGridSquare target = getGridSquare(newRow, newCol);
                this.addNoteToSquare(newRow, newCol, 1, Settings.getnRowsSquare(), (MyComponent) this, this.controller, this, this.controller.getCam(),
                        note.getChannel(),
                        note.getTrack(),
                        note.getVelocity(),
                        true, // assumim visible
                        false, // no muttada
                        false, // no lligada
                        false // no puntejada
                );
            }
        }
    }

    public boolean isValidCell(int row, int col) {
        if (row < 0) {
            return false;
        }
        if (row >= nKeys) {
            return false;
        }
        if (col < 0) {
            return false;
        }
        if (col >= nRows) {
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------------------------
    // Mètodes del changeMap (mapa de canvis per columna)
    // ---------------------------------------------------------------------------

    /**
     * Registra (o fusiona) un ScoreChange a la columna indicada.
     * Si ja hi ha una entrada, es fusionen els camps no-null.
     *
     * @param col    columna de partitura
     * @param change canvis a registrar
     */
    public void setScoreChange(int col, ScoreChange change) {
        ScoreChange existing = changeMap.get(col);
        if (existing == null) {
            existing = new ScoreChange();
            changeMap.put(col, existing);
        }
        existing.mergeFrom(change);
    }

    /**
     * Substitueix l'entrada sencera del changeMap a la columna indicada.
     * A diferència de {@link #setScoreChange}, no fusiona: el que hi hagi es
     * descarta. Si {@code change} és null o buit, l'entrada s'elimina.
     * <p>
     * L'usen la col·locació, l'edició i l'esborrat de marques i els events
     * d'undo/redo, que necessiten deixar la columna exactament en un estat
     * conegut.
     *
     * @param col    columna de partitura
     * @param change entrada nova (null o buida = esborrar l'entrada)
     */
    public void putScoreChange(int col, ScoreChange change) {
        if (change == null || change.isEmpty()) {
            changeMap.remove(col);
        } else {
            changeMap.put(col, change.copy());
        }
    }

    /**
     * Retorna el ScoreChange efectiu a la columna indicada, acumulant
     * tots els canvis de les columnes anteriors o iguals a {@code col}.
     * Els camps null indiquen que aquell paràmetre no ha estat mai modificat.
     *
     * @param col columna de partitura
     * @return ScoreChange acumulat (pot tenir tots els camps null si changeMap és buit)
     */
    public ScoreChange getEffectiveChange(int col) {
        ScoreChange result = new ScoreChange();
        // headMap(col, true) = claus <= col: el canvi a la columna X
        // entra en vigor exactament a X, no un pas abans.
        for (ScoreChange sc : changeMap.headMap(col, true).values()) {
            result.mergeFrom(sc);
        }
        result.repeats.clear();   // una repetició és d'una columna: no queda vigent
        result.part = null;       // i el títol d'una part, també
        return result;
    }

    /**
     * Buida el mapa de canvis per columna.
     */
    public void clearChangeMap() {
        changeMap.clear();
    }

    /**
     * Retorna el mapa de canvis per columna (lectura). Útil per a components
     * com MyChordSymbolLine que necessiten consultar les marques de canvi.
     */
    public java.util.TreeMap<Integer, ScoreChange> getChangeMap() {
        return changeMap;
    }

    /**
     * Calcula les posicions de les línies de beat i de compàs per a totes les
     * columnes de la partitura, tenint en compte els canvis de compàs registrats
     * al {@code changeMap}. Útil per a {@code MyChordSymbolLine} i
     * {@code MyLyrics} que necessiten dibuixar les mateixes línies.
     *
     * @param numCols   nombre de columnes (longitud dels arrays de sortida)
     * @param isBeat    array de sortida: {@code true} si la columna és inici de beat
     * @param isMeasure array de sortida: {@code true} si la columna és inici de compàs
     */
    /**
     * Retorna la primera columna del compàs que conté {@code col}.
     * Si {@code col} ja és l'inici d'un compàs, el retorna directament.
     * Gestiona canvis de compàs mid-score via computeBeatMeasureLines.
     *
     * @param col columna clicada (0-based)
     * @return primera columna del compàs corresponent
     */
    public int getFirstColOfCurrentMeasure(int col) {
        if (col <= 0) return 0;
        // Calcula fins a col+1 (només necessitem isMeasure[0..col])
        boolean[] isMeasure = new boolean[col + 1];
        computeBeatMeasureLines(col + 1, null, isMeasure);
        for (int c = col; c >= 0; c--) {
            if (isMeasure[c]) return c;
        }
        return 0;
    }

    /**
     * Retorna el número de compàs (1-based), el beat dins del compàs (1-based)
     * i la columna dins del beat (0-based) a la columna {@code col},
     * tenint en compte els canvis de compàs del changeMap.
     *
     * @param col columna (0-based)
     * @return array de tres elements: [measureNumber, beatNumber, colInBeat], els dos primers 1-based
     */
    public int[] getMeasureAndBeatAt(int col) {
        if (col < 0) return new int[]{1, 1, 0};

        int curNColsBeat     = (baseNColsBeat     > 0) ? baseNColsBeat     : Settings.getnColsBeat();
        int curNBeatsMeasure = (baseNBeatsMeasure  > 0) ? baseNBeatsMeasure  : getNumBeatsMeasure();
        int colInBeat        = 0;
        int beatInMeasure    = 0;
        int measure          = Settings.isHasAnacrusis() ? 0 : 1;
        int beat             = 1;  // 1-based
        int beatCol          = 0;  // 0-based col within beat at `col`

        for (int c = 0; c <= col; c++) {
            // Aplica canvis de compàs registrats exactament en aquesta columna
            ScoreChange sc = changeMap.get(c);
            if (sc != null) {
                if (sc.nColsBeat     != null) curNColsBeat     = sc.nColsBeat;
                if (sc.nBeatsMeasure != null) curNBeatsMeasure = sc.nBeatsMeasure;
                if (sc.nColsBeat != null || sc.nBeatsMeasure != null || sc.nColsQuarter != null) {
                    colInBeat     = 0;
                    beatInMeasure = 0;
                } else if (sc.colInBeatPhase != null || sc.measurePhase != null) {
                    colInBeat     = (sc.colInBeatPhase != null) ? sc.colInBeatPhase : 0;
                    beatInMeasure = (sc.measurePhase   != null) ? sc.measurePhase   : 0;
                }
                // Una marca de tempo, tonalitat o volum NO toca el comptador de compàs.
            }

            // Inici de beat
            if (colInBeat == 0) {
                // Inici de compàs
                if (beatInMeasure == 0) {
                    if (c > 0) measure++;  // col 0 ja és el compàs 1
                    beat = 1;
                } else {
                    beat = beatInMeasure + 1;
                }
            }

            beatCol = colInBeat;  // posició 0-based dins del beat per a `c`
            colInBeat++;
            if (colInBeat >= curNColsBeat) {
                colInBeat = 0;
                beatInMeasure++;
                if (beatInMeasure >= curNBeatsMeasure) beatInMeasure = 0;
            }
        }

        return new int[]{measure, beat, beatCol};
    }

    /** Returns the first score column of the given measure number, or -1 if out of range. */
    public int getFirstColOfMeasure(int targetMeasure) {
        int curNColsBeat     = (baseNColsBeat     > 0) ? baseNColsBeat     : Settings.getnColsBeat();
        int curNBeatsMeasure = (baseNBeatsMeasure > 0) ? baseNBeatsMeasure : getNumBeatsMeasure();
        int colInBeat        = 0;
        int beatInMeasure    = 0;
        int measure          = Settings.isHasAnacrusis() ? 0 : 1;
        int limit = Math.min(controller.getAllPurposeScore().getLastColWritten() + curNColsBeat * curNBeatsMeasure * 2, getNumCols() - 1);
        if (targetMeasure < measure) return -1;
        for (int c = 0; c <= limit; c++) {
            ScoreChange sc = changeMap.get(c);
            if (sc != null) {
                if (sc.nColsBeat     != null) curNColsBeat     = sc.nColsBeat;
                if (sc.nBeatsMeasure != null) curNBeatsMeasure = sc.nBeatsMeasure;
                if (sc.nColsBeat != null || sc.nBeatsMeasure != null || sc.nColsQuarter != null) {
                    colInBeat = 0; beatInMeasure = 0;
                } else if (sc.colInBeatPhase != null || sc.measurePhase != null) {
                    colInBeat     = (sc.colInBeatPhase != null) ? sc.colInBeatPhase : 0;
                    beatInMeasure = (sc.measurePhase   != null) ? sc.measurePhase   : 0;
                }
                // Una marca de tempo, tonalitat o volum NO toca el comptador de compàs.
            }
            if (colInBeat == 0 && beatInMeasure == 0) {
                if (c > 0) measure++;
                if (measure == targetMeasure) return c;
                if (measure > targetMeasure) return -1;
            }
            colInBeat++;
            if (colInBeat >= curNColsBeat) {
                colInBeat = 0;
                beatInMeasure++;
                if (beatInMeasure >= curNBeatsMeasure) beatInMeasure = 0;
            }
        }
        return -1;
    }

    public void computeBeatMeasureLines(int numCols, boolean[] isBeat, boolean[] isMeasure) {
        // Usa els valors de base (col 0), no els valors globals de Settings que
        // applyChangesAt pot haver modificat per a la posició del playbar.
        int curNColsBeat     = (baseNColsBeat    > 0) ? baseNColsBeat    : Settings.getnColsBeat();
        int curNBeatsMeasure = (baseNBeatsMeasure > 0) ? baseNBeatsMeasure : getNumBeatsMeasure();
        int colInBeat       = 0;
        int beatInMeasure   = 0;

        for (int col = 0; col < numCols; col++) {
            // Aplica canvis de compàs registrats exactament en aquesta columna
            ScoreChange sc = changeMap.get(col);
            if (sc != null) {
                boolean hasMeterChange = (sc.nColsBeat != null || sc.nBeatsMeasure != null
                                          || sc.nColsQuarter != null);
                if (sc.nColsBeat     != null) curNColsBeat     = sc.nColsBeat;
                if (sc.nBeatsMeasure != null) curNBeatsMeasure = sc.nBeatsMeasure;
                if (hasMeterChange) {
                    // Canvi explícit de compàs: reinicia a (0,0).
                    // Ignora measurePhase/colInBeatPhase que podrien haver quedat
                    // d'una correcció d'inserció anterior a la mateixa columna.
                    colInBeat     = 0;
                    beatInMeasure = 0;
                } else if (sc.colInBeatPhase != null || sc.measurePhase != null) {
                    // SC de fase pura (de fixBarlinePhasesAfterInsert):
                    // usa la fase guardada per preservar l'alineació de barres.
                    colInBeat     = (sc.colInBeatPhase != null) ? sc.colInBeatPhase : 0;
                    beatInMeasure = (sc.measurePhase   != null) ? sc.measurePhase   : 0;
                }
                // Un SC sense canvi de compàs ni fase (una marca de tempo, tonalitat o
                // volum) NO toca el comptador: abans el reiniciava a (0,0) i apareixia
                // una barra de compàs sense cap relació a la columna de la marca.
            }

            if (colInBeat == 0) {
                if (isBeat    != null) isBeat[col]    = true;
                if (beatInMeasure == 0 && isMeasure != null) isMeasure[col] = true;
            }

            colInBeat++;
            if (colInBeat >= curNColsBeat) {
                colInBeat = 0;
                beatInMeasure++;
                if (beatInMeasure >= curNBeatsMeasure) beatInMeasure = 0;
            }
        }
    }

    private Thread playThread;
    //private volatile boolean isPlaying = false;
    private long nanosPerStep = 125_000_000; // per exemple, 125 ms = 125_000_000 ns
    private int playingCol;

//    public void startPlayback() {
//        MyCamera cam = this.controller.getCam(); 
//        if (cam.isPlaying()) return;
//        cam.setPlaying(true);
//        this.playingCol = this.getCurrentCol(); // <–– usa l'atribut, no variable local
//
//        playThread = new Thread(() -> {
//            long nextStep = System.nanoTime();
//
//            while (cam.isPlaying() && playingCol < nCols) {
//                long now = System.nanoTime();
//
//                if (now >= nextStep) {
//                    playScoreCol(playingCol++);
//                    nextStep += nanosPerStep;
//                } else {
//                    long sleepTime = (nextStep - now) / 1_000_000;
//                    if (sleepTime > 1) {
//                        try {
//                            Thread.sleep(sleepTime);
//                        } catch (InterruptedException e) {
//                            break;
//                        }
//                    } else {
//                        Thread.yield();
//                    }
//                }
//            }
//
//            cam.setPlaying(false);
//        });
//        playThread.setDaemon(true);
//        playThread.start();
//    }
//    public void stopPlayback() {
//        this.controller.getCam().setPlaying(false);
//        if (playThread != null && playThread.isAlive()) {
//            playThread.interrupt();
//        }
//    }
//    public boolean isIsPlaying() {
//        return isPlaying;
//    }
//
//    public void setIsPlaying(boolean isPlaying) {
//        this.isPlaying = isPlaying;
//    }

    // =========================================================================
    // Column insert / delete
    // =========================================================================

    /** [CA] Mou n columnes a la dreta les entrades de col en amunt. / [EN] Shifts entries at or after col right by n. */
    private <V> void shiftMapEntriesRight(Map<Integer, V> map, int col, int n) {
        List<Integer> keys = new ArrayList<>();
        for (Integer k : map.keySet()) if (k >= col) keys.add(k);
        keys.sort(Collections.reverseOrder());
        for (Integer k : keys) map.put(k + n, map.remove(k));
    }

    /** [CA] Treu les entrades de col a col+n-1 i corre les altres. / [EN] Drops entries in the range and shifts the rest left. */
    private <V> void shiftMapEntriesLeft(Map<Integer, V> map, int col, int n) {
        List<Integer> keys = new ArrayList<>();
        for (Integer k : map.keySet()) if (k >= col) keys.add(k);
        Collections.sort(keys);
        for (Integer k : keys) {
            V val = map.remove(k);
            if (k >= col + n) map.put(k - n, val);
        }
    }

    /** [CA] Posa una casella a la graella amb la columna al dia. / [EN] Puts a square in the grid, updating its column. */
    private void posaCasella(int r, int c, MyGridSquare sq) {
        grid[r][c] = sq;
        if (sq != null) {
            sq.scoreCol = c;
            sq.parentFirstCol = c;
        }
    }

    /**
     * [CA] Les marques de repetició que tanquen el que hi ha abans de {@code col} (final de
     * repetició, D.C., Fine…). Pertanyen al compàs anterior: en inserir o esborrar
     * columnes a {@code col} s'han de quedar on són.
     * <p>
     * [EN] The repeat marks closing what comes before {@code col}; they belong to the
     * previous measure and stay put when columns are inserted or deleted at {@code col}.
     */
    private java.util.TreeSet<String> marquesQueTanquen(int col) {
        java.util.TreeSet<String> r = RepeatMarks.newSet();
        ScoreChange sc = changeMap.get(col);
        if (sc != null) for (String t : sc.repeats) if (RepeatMarks.isCloser(t)) r.add(t);
        return r;
    }

    /** [CA] Treu marques de repetició d'una columna; {@code null}, totes. / [EN] Removes repeat marks from a column; {@code null} for all. */
    public void treuMarques(int col, java.util.Collection<String> marques) {
        ScoreChange sc = changeMap.get(col);
        if (sc == null) return;
        sc = sc.copy();
        if (marques == null) sc.repeats.clear(); else sc.repeats.removeAll(marques);
        putScoreChange(col, sc);
    }

    /** [CA] Afegeix marques de repetició a una columna, sense tocar-hi la resta. / [EN] Adds repeat marks to a column. */
    public void posaMarques(int col, java.util.Collection<String> marques) {
        if (marques.isEmpty()) return;
        ScoreChange sc = changeMap.get(col);
        sc = sc == null ? new ScoreChange() : sc.copy();
        sc.repeats.addAll(marques);
        putScoreChange(col, sc);
    }

    /**
     * [CA] Insereix {@code n} columnes a {@code col} i corre la resta cap a la dreta,
     * tot d'un cop. Amb {@code extendLinked}, les notes que travessen el punt
     * d'inserció s'allarguen.
     * <p>
     * [EN] Inserts {@code n} columns at {@code col} in one go. With
     * {@code extendLinked}, notes across the insertion point are extended.
     *
     * @param col [CA] primera columna nova / [EN] first new column
     * @param n [CA] quantes / [EN] how many
     * @param extendLinked [CA] allarga les notes que hi passen / [EN] extend notes across it
     */
    public void insertColumns(int col, int n, boolean extendLinked) {
        invalidateStopMarker();
        if (col < 0 || col >= nCols || n <= 0) return;
        n = Math.min(n, nCols - col);
        for (int r = 0; r < nKeys + 2 * BUFFER; r++) {
            MyGridSquare pas = grid[r][col];
            for (int c = nCols - 1; c >= col + n; c--) posaCasella(r, c, grid[r][c - n]);
            for (int c = col; c < col + n; c++) grid[r][c] = null;
            if (!extendLinked || pas == null) continue;
            for (MyGridSquare.SubSquare ss : new ArrayList<>(pas.getPoliNotes())) {
                if (!ss.isLinked()) continue;
                for (int c = col; c < col + n; c++) copiaNota(r, c, ss, true);
            }
        }
        shiftMapEntriesRight(chordSymbolLine,     col, n);
        shiftMapEntriesRight(backgroundChordLine, col, n);
        java.util.TreeSet<String> tanquen = marquesQueTanquen(col);
        shiftMapEntriesRight(changeMap,           col, n);
        treuMarques(col + n, tanquen);
        posaMarques(col, tanquen);
        shiftMapEntriesRight(messages,            col, n);
        shiftMapEntriesRight(midiMessages,        col, n);
    }

    /** [CA] Afegeix a una casella una còpia de la nota. / [EN] Adds a copy of the note to a square. */
    private void copiaNota(int r, int c, MyGridSquare.SubSquare ss, boolean linked) {
        addNoteToSquare(r - BUFFER, c, 1, Settings.getnRowsSquare(),
                (MyComponent) this, this.controller, this, this.cam,
                ss.getChannel(), ss.getTrack(), ss.getVelocity(),
                ss.isStoredVisible(), ss.isStoredMuted(), linked, ss.isDotted());
    }

    /**
     * [CA] Esborra les {@code n} columnes que comencen a {@code col} i corre la resta
     * cap a l'esquerra, tot d'un cop. Si el cap d'una nota cau dins del tros
     * esborrat i la nota en surt, el que en queda passa a tenir cap propi.
     * <p>
     * [EN] Deletes {@code n} columns from {@code col} in one go. What is left of a
     * note whose head was deleted becomes a note of its own.
     *
     * @param col [CA] primera columna / [EN] first column
     * @param n [CA] quantes / [EN] how many
     */
    public void deleteColumns(int col, int n) {
        invalidateStopMarker();
        if (col < 0 || col >= nCols || n <= 0) return;
        n = Math.min(n, nCols - col);
        for (int r = 0; r < nKeys + 2 * BUFFER; r++) {
            MyGridSquare seg = col + n < nCols ? grid[r][col + n] : null;
            java.util.Set<MyGridSquare.SubSquare> capNou = new java.util.HashSet<>();
            if (seg != null) {
                for (MyGridSquare.SubSquare ss : seg.getPoliNotes()) {
                    if (ss.isLinked() && capDins(r, col, col + n - 1, ss)) capNou.add(ss);
                }
            }
            for (int c = col; c < nCols - n; c++) posaCasella(r, c, grid[r][c + n]);
            for (int c = nCols - n; c < nCols; c++) grid[r][c] = null;
            if (capNou.isEmpty()) continue;
            // Casella nova, i no la vella retocada: la vella pot ser en un estat desat.
            grid[r][col] = null;
            for (MyGridSquare.SubSquare ss : new ArrayList<>(seg.getPoliNotes())) {
                copiaNota(r, col, ss, ss.isLinked() && !capNou.contains(ss));
            }
        }
        shiftMapEntriesLeft(chordSymbolLine,     col, n);
        shiftMapEntriesLeft(backgroundChordLine, col, n);
        java.util.TreeSet<String> tanquen = marquesQueTanquen(col);
        shiftMapEntriesLeft(changeMap,           col, n);
        posaMarques(col, tanquen);
        shiftMapEntriesLeft(messages,            col, n);
        shiftMapEntriesLeft(midiMessages,        col, n);
    }

    /** [CA] Cert si la nota que continua amb {@code ss} comença entre les columnes a i b. / [EN] True if its head is in [a, b]. */
    private boolean capDins(int r, int a, int b, MyGridSquare.SubSquare ss) {
        for (int c = b; c >= a; c--) {
            MyGridSquare sq = grid[r][c];
            if (sq == null) return c < b;
            boolean hiEs = false;
            for (MyGridSquare.SubSquare o : sq.getPoliNotes()) {
                if (o.getTrack() != ss.getTrack() || o.getChannel() != ss.getChannel()) continue;
                if (!o.isLinked()) return true;
                hiEs = true;
            }
            if (!hiEs) return c < b;
        }
        return false;
    }

    /**
     * [CA] Tot el que depèn de les columnes: notes, acords, marques i missatges.
     * Serveix per desfer d'un cop un canvi que en toca moltes.
     * [EN] Everything indexed by column, to undo a wide change in one step.
     */
    public final class State {
        private final MyGridSquare[][] caselles;
        private final List<Map<Integer, Object>> mapes = new ArrayList<>();
        private final int ultima = controller.getAllPurposeScore().getLastColWritten();

        private State(int nc) {
            caselles = new MyGridSquare[grid.length][];
            for (int r = 0; r < grid.length; r++) caselles[r] = java.util.Arrays.copyOf(grid[r], Math.min(nc, nCols));
            for (Map<Integer, Object> m : mapesPerColumna()) mapes.add(new HashMap<>(m));
            for (Map.Entry<Integer, Object> e : mapes.get(0).entrySet()) e.setValue(((ScoreChange) e.getValue()).copy());
        }

        /** [CA] Torna la partitura a aquest estat. / [EN] Puts the score back to this state. */
        public void restaura() {
            invalidateStopMarker();
            for (int r = 0; r < grid.length; r++)
                for (int c = 0; c < nCols; c++) posaCasella(r, c, c < caselles[r].length ? caselles[r][c] : null);
            List<Map<Integer, Object>> ara = mapesPerColumna();
            for (int i = 0; i < ara.size(); i++) {
                ara.get(i).clear();
                ara.get(i).putAll(mapes.get(i));
            }
            for (Map.Entry<Integer, ScoreChange> e : changeMap.entrySet()) e.setValue(e.getValue().copy());
            controller.getAllPurposeScore().setLastColWritten(ultima);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<Map<Integer, Object>> mapesPerColumna() {
        return (List) List.of(changeMap, chordSymbolLine, backgroundChordLine, messages, midiMessages);
    }

    /** [CA] Les caselles d'una columna deixen de veure's com si sonessin. / [EN] Squares of a column stop looking lit. */
    public void updateColorsAt(int col) {
        for (int row = 0; row < nKeys; row++) {
            MyGridSquare sq = getGridSquare(row, col);
            if (sq != null) sq.updateColor();
        }
    }

    /** [CA] Desa l'estat de les primeres {@code nc} columnes. / [EN] Saves the first {@code nc} columns. */
    public State saveState(int nc) {
        return new State(nc);
    }
}
