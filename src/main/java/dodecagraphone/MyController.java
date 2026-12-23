/*
 * PolyForm Noncommercial License 1.0.0
 * Copyright (c) 2024-2026 Pau Bofill. Powered by Claude AI.
 * Full license / Llicència completa: LICENSE (project root / arrel del projecte)
 */
package dodecagraphone;

import dodecagraphone.ui.DrawKit;
import dodecagraphone.model.MyChoice;
import dodecagraphone.model.MyKeyCircles;
import dodecagraphone.model.RepeatMarks;
import dodecagraphone.model.component.MyExercise;
import dodecagraphone.model.component.MyButtonPanel;
import dodecagraphone.model.InstrumentRange;
import dodecagraphone.model.RepeatPlan;
import dodecagraphone.model.ToneRange;
import dodecagraphone.model.mxl.FitxerPartitura;
import dodecagraphone.model.mxl.MidiColumnes;
import javax.sound.midi.InvalidMidiDataException;
import dodecagraphone.model.color.ColorSets;
import dodecagraphone.model.MyTempo;
import dodecagraphone.model.chord.Chord;
import dodecagraphone.model.component.MyCamera;
import dodecagraphone.model.component.MyChordSymbolLine;
import dodecagraphone.model.component.MyLyrics;
import dodecagraphone.model.component.MyAllPurposeScore;
import dodecagraphone.model.component.MyButton;
import dodecagraphone.model.component.MyCircularButton;
import dodecagraphone.model.component.MyComponent;
import dodecagraphone.model.component.MyGridSquare;
import dodecagraphone.model.component.MyGridScore;
import dodecagraphone.model.component.MyMidiScore;
import dodecagraphone.model.component.MyScreen;
import dodecagraphone.model.component.MySlide;
import dodecagraphone.model.component.MyStatusLine;
import dodecagraphone.model.component.MyXiloKey;
import dodecagraphone.model.component.MyXiloKeyboard;
import dodecagraphone.model.exercise.exerciseList.MyExerciseList;
import dodecagraphone.model.mixer.MyMixer;
import dodecagraphone.model.mixer.MyTrack;
import dodecagraphone.model.sound.SampleOrMidi;
import dodecagraphone.model.sound.SoundWithMidi;
import dodecagraphone.teclesControl.ChordEvent;
import dodecagraphone.teclesControl.ClipChord;
import dodecagraphone.teclesControl.ClipLyric;
import dodecagraphone.teclesControl.ClipNote;
import dodecagraphone.teclesControl.ColumnEvent;
import dodecagraphone.teclesControl.Event;
import dodecagraphone.teclesControl.MouseSequence;
import dodecagraphone.teclesControl.MoveNoteEvent;
import dodecagraphone.teclesControl.PasteEvent;
import dodecagraphone.teclesControl.PilaEvents;
import dodecagraphone.teclesControl.ScoreChangeEvent;
import dodecagraphone.ui.AppConfig;
import dodecagraphone.ui.I18n;
import dodecagraphone.ui.MeterDialog;
import dodecagraphone.ui.MeterDialog.MeterData;
import dodecagraphone.ui.MyDialogs;
import dodecagraphone.ui.MyNewPanel;
import dodecagraphone.ui.MyUserInterface;
import dodecagraphone.ui.DodecagramPdfPrinter;
import dodecagraphone.ui.SVGandPDF;
import dodecagraphone.ui.Settings;
import dodecagraphone.ui.Utilities;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics2D;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.Track;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * [CA] Controlador principal de l'aplicació DoDeReBu. Gestiona tota la lògica
 * d'interacció: events de ratolí (press/drag/release), edició de notes (ADD, ERASE,
 * EXTEND, MOVE, SELECT, PASTE), sistema undo/redo, reproducció MIDI, canvis de
 * paràmetres (tempo, to, compàs, volum), gestió de fitxers (new/load/save),
 * exercicis d'ear training i inserció/eliminació de columnes.
 * <p>
 * La classe connecta el model ({@link dodecagraphone.model.component.MyAllPurposeScore},
 * {@link dodecagraphone.model.component.MyChordSymbolLine},
 * {@link dodecagraphone.model.component.MyLyrics},
 * {@link dodecagraphone.model.component.MyCamera}, etc.) amb la vista
 * ({@link dodecagraphone.ui.MyUserInterface}, {@link dodecagraphone.model.component.MyButtonPanel}).
 * <p>
 * [EN] Main application controller for DoDeReBu. Manages all interaction logic:
 * mouse events (press/drag/release), note editing (ADD, ERASE, EXTEND, MOVE,
 * SELECT, PASTE), undo/redo system, MIDI playback, parameter changes (tempo, key,
 * time signature, volume), file management (new/load/save), ear-training exercises
 * and column insert/delete.
 * <p>
 * The class connects the model ({@link dodecagraphone.model.component.MyAllPurposeScore},
 * {@link dodecagraphone.model.component.MyChordSymbolLine},
 * {@link dodecagraphone.model.component.MyLyrics},
 * {@link dodecagraphone.model.component.MyCamera}, etc.) with the view
 * ({@link dodecagraphone.ui.MyUserInterface}, {@link dodecagraphone.model.component.MyButtonPanel}).
 *
 * @author Pau Bofill
 * @author Claude IA
 * @version 5.0
 */
public class MyController {

//    private int aux = 0;
//   private final String exerciseListName = "Blues";
//    private final String exerciseListName = "Test";
//    private final String exerciseListName = "Saxo";
//    private final String exerciseListName = "Miri";
//    private final String exerciseListName = "UYE";
    private String[] getExerciseListNames() {
        return ToneRange.isMetallophone()
                ? new String[]{"DoDeReBuExercises"}
                : new String[]{"DoDeReBuExercises", "EarTraining", "Jazz"};
    }
    private String exerciseListName;
    private boolean exercisesOn;

    // private Camera cam;
    private final MyUserInterface ui;
    private final MyScreen screen;
    private MyXiloKeyboard keyboard;
    private MyAllPurposeScore allPurposeScore;
    // private MyAllPurposeScore patternScore;
    private final MyChordSymbolLine myChordSymbolLine;
    private final MyLyrics myLyrics;
    private final MyCamera cam;
    private final MyButtonPanel buttons;
    private final MyStatusLine statusLine;
    private static int ntimes = 0;
    // private static boolean doRedraw = true;
    private int previousRow;
    private int previousCol;

    private MyMixer mixer;

    private String currentMidiFile = "";

    //    private MyButtonPanel buttons;
    private int lastXiloKeyPressed;
    private int lastRowPressed;
    private int lastColPressed;
    private int lastButtonPressed;
    private boolean turningOn;
    private enum DragMode { NONE, ADD, ERASE, EXTEND_PENDING, EXTEND_RIGHT, EXTEND_LEFT, MOVE, SELECT, PASTE, LYRICS_SELECT }
    private DragMode dragMode = DragMode.NONE;
    private int extendStartRow = -1;
    private int extendStartCol = -1;
    // MOVE mode state
    private int moveNoteOrigRow = -1;
    private int moveCurrentRow = -1;
    private int moveNoteOrigHeadCol = -1;
    private int moveNoteLength = 0;
    private int moveCurrentHeadCol = -1;
    private int moveClickOffset = 0;
    private int moveCh = -1;
    private int moveTr = -1;
    private int[] moveVelocities;
    private boolean[] moveVisibles;
    private boolean[] moveMuteds;
    private boolean[] moveLinkeds;
    private boolean moveDotted;
    // SELECT mode state
    private int selStartRow = -1;
    private int selStartCol = -1;
    private int selEndRow   = -1;
    private int selEndCol   = -1;
    private boolean selectionActive = false;
    // Marca de canvi seleccionada a la franja d'acords (-1 / null = cap)
    private int selectedMarkCol = -1;
    private MyChordSymbolLine.MarkKind selectedMarkKind = null;
    /** [CA] La marca de repetició seleccionada, si ho és ({@code RepeatMarks}). / [EN] The selected repeat mark, if any. */
    private String selectedMarkToken = null;
    /** [CA] El clic que col·loca la marca pendent portava Ctrl: va al temps exacte. / [EN] Ctrl held: place at the exact beat. */
    private boolean pendingExact = false;
    // Auto-scroll durant SELECT drag
    private Timer    selAutoScrollTimer = null;
    private int      selAutoScrollDir   = 0;   // +1 = dreta, -1 = esquerra
    private double   lastSelectDragY    = 0;   // última Y del ratolí en SELECT drag
    // Clipboard
    private List<ClipNote> clipboard = null;
    private List<ClipChord> clipboardChords = new ArrayList<>();
    private List<ClipLyric> clipboardLyrics = new ArrayList<>();
    private boolean clipboardMultiTrack = false;
    private boolean clipboardTipVisible = false;
    /** Instant (nanoTime) en què va acabar l'última reproducció. S'usa per detectar idle llarg. */
    private volatile long lastPlayEndNanos = 0;
    // PASTE mode state
    private boolean pendingPaste = false;
    private int pasteCurrentRow = -1;
    private int pasteCurrentCol = -1;
    private int pasteCh = -1;
    private int pasteTr = -1;
    private boolean pasteDotted = false;
    private MyExerciseList exerciseList;
    private Thread replicador;
    private MyGridSquare firstNote = null;
    private MyGridSquare lastNote = null;
    /** True if firstNote was already linked before the EXTEND_LEFT drag touched it. */
    private boolean firstNoteWasLinkedBeforeDrag = false;
    private boolean needsSaving = false;

    /**
     * [CA] Marca (o desmarca) la partitura com a modificada. L'usa l'edició de
     * la lletra, que muta el model des de {@code MyLyrics} sense passar per cap
     * de les rutes del controlador que ja ho marquen.
     * <p>
     * [EN] Marks (or unmarks) the score as modified. Used by lyrics editing,
     * which mutates the model from {@code MyLyrics} without going through any
     * of the controller routes that already set the flag.
     *
     * @param v [CA] cert si hi ha canvis sense desar / [EN] true if there are unsaved changes
     */
    public void setNeedsSaving(boolean v) {
        this.needsSaving = v;
    }
    private boolean drumsMode = false;
    private boolean tremoloActive = false;
    private int lastMelodyTrackId = 0;
    /** [CA] Si el teclat s'ha dibuixat amb el patró amagat (mode bateria). */
    private boolean keyboardShownAsDrums = false;
    private volatile boolean needsDrawing = true;
    private boolean printing = false;

    private final PilaEvents pilaEvents = new PilaEvents();
    private MouseSequence mouseSequence = null;

    /**
     * Canvi de paràmetre pendent de col·locació per part de l'usuari.
     * Quan és no-null, el pròxim clic al grid col·loca el canvi a aquella columna.
     */
    private MyGridScore.ScoreChange pendingChange = null;
    private int pendingTransposeStep = 0;
    /**
     * [CA] Track i velocitat anteriors quan el canvi pendent és de volum. El
     * volum s'aplica al mixer abans de col·locar la marca (perquè l'usuari el
     * senti), de manera que cancel·lar ha de poder-lo desfer. -1 = cap.
     * <p>
     * [EN] Previous track and velocity when the pending change is a volume one.
     * The volume is applied to the mixer before the mark is placed (so the user
     * can hear it), so cancelling must be able to undo it. -1 = none.
     */
    private int pendingVolumeTrackId = -1;
    private int pendingVolumePrevVelocity = -1;
    /** Columna de la marca que s'està editant amb Spd+/-/Vol+/-; -1 = cap gest obert. */
    private int gestureMarkCol = -1;
    /** Entrada del changeMap abans d'obrir el gest (null = no n'hi havia). */
    private MyGridScore.ScoreChange gestureOldEntry = null;

    private String pendingColumnOp = null;
    private int pendingColumnN = 1;
    private javax.swing.JDialog pendingColumnDialog = null;

    private SampleOrMidi instrument;
//    private int numBeatsMeasure;
//    private int beatFigure;
//    private int numMeasuresPage;
//    private int totalNumMeasures;
//    private int numGridSquaresBeat;
//    private int tempo;

    /**
     * [CA] Construeix el controlador i inicialitza tots els components de la UI
     * (graella, teclat, càmera, botons, franja d'acords, línia de lletra). Es crida
     * una sola vegada en arrencar l'aplicació.
     * <p>
     * [EN] Builds the controller and initialises all UI components (grid, keyboard,
     * camera, buttons, chord strip, lyrics strip). Called once at application startup.
     *
     * @param ui [CA] finestra principal de l'aplicació / [EN] main application window
     */
    public MyController(MyUserInterface ui) {
        //Settings.initSettings();
        Settings.initSettings();
        MyDialogs.initDialogs();
        this.ui = ui;
        ColorSets.initColors();
        instrument = new SampleOrMidi("Midi");
//        "BflatClarinet";
//        "Xylophone";        
        ToneRange.setInstrument(instrument.getInstrument());
        if (SampleOrMidi.isMidi()) {
            SoundWithMidi.initMidi(this);
        }
        boolean left = true;
        this.screen = new MyScreen(0, 0, (int) Settings.getnColsScreen(), (int) Settings.getnRowsScreen(), null, this);
        this.cam = new MyCamera(Settings.getCamFirstCol(left), Settings.getCamFirstRow(), Settings.getnColsCam(), Settings.getnRowsCam(), 
                this.screen, this);
        this.allPurposeScore = new MyAllPurposeScore(this);
        this.setAllPurposeScore(allPurposeScore);
        this.allPurposeScore.setUseScreenKeyboardRight(!left);
        this.allPurposeScore.setDefaultDelay();
        this.cam.setPlayBar(Settings.getPlayBarCol(left)+this.allPurposeScore.getDelay(left));
        this.cam.setScore(allPurposeScore);
        this.cam.add(allPurposeScore);
        this.myChordSymbolLine = new MyChordSymbolLine(Settings.getChordFirstCol(), Settings.getChordFirstRow(), Settings.getnColsChord(), Settings.getnRowsChord(), this.cam, this, this.allPurposeScore);
        this.cam.setSymbolLine(myChordSymbolLine);
        this.cam.add(myChordSymbolLine);
        this.myLyrics = new MyLyrics(Settings.getLyricsFirstCol(), Settings.getLyricsFirstRow(), Settings.getnColsLyrics(), Settings.getnRowsLyrics(), this.cam, this, this.allPurposeScore);
        this.cam.setLyrics(myLyrics);
        this.cam.add(myLyrics);
        this.cam.reset();
        this.buttons = new MyButtonPanel(Settings.getFirstColControl(), Settings.getControlFirstRow(), Settings.getnColsControl(), Settings.getnRowsControl(), this.screen, this);
        this.statusLine = new MyStatusLine(Settings.getStatusFirstCol(), Settings.getStatusFirstRow(), Settings.getnColsStatus(), Settings.getnRowsStatus(), this.screen, this);
        boolean showChoice = true;
        this.keyboard = new MyXiloKeyboard(Settings.getKeyboardFirstCol(left), Settings.getKeyboardFirstRow(), Settings.getnColsKeyboard(),
                Settings.getnRowsKeyboard(), !left, this.screen, this, showChoice, Settings.getnKeysKeyboard());
        // System.out.println("MyController::MyController: Xilokey.width =" + this.keyboard.getKeyboard().get(10).getWidth());
        this.allPurposeScore.setKeyboard(this.keyboard);
        this.allPurposeScore.getChoice().setNoneChoice();
        this.allPurposeScore.updateStripsNKeyboard();
        this.setDefaultTrack();
//        this.screen.add(cam);
        this.screen.add(keyboard);
        this.screen.add(statusLine);
        this.screen.add(buttons);
        this.screen.add(cam);
        this.allPurposeScore.placeChromaticDescendingScore();
        this.allPurposeScore.updateStopMarker();
        int tempo = Settings.getDefaultTempo();
        MyTempo.setTempo(tempo);
//        MyTempo.checkTempo();
        this.lastXiloKeyPressed = -1;
        this.lastRowPressed = -1;
        this.lastButtonPressed = -1;
        this.turningOn = false;
        this.allPurposeScore.setShowNoteNames(true);
        this.allPurposeScore.setUseScreenKeyboardRight(!left);
        this.allPurposeScore.resetMetadata();
        this.updateTextOfButtons();
        this.ui.getContentPane().setSize((int) screen.getComponentWidth(), (int) screen.getComponentHeight());
        this.ui.pack();
        this.needsSaving = false;

//this.setScreenKeyboardRight(false); 
// WHY? Si no ho poso no inicialitza bé Offscreen
//boolean left = !right;
//this.allPurposeScore.setUseScreenKeyboardRight(right);
//this.screen.setDimensions(0, 0, (int) Settings.getnColsScreen(), (int) Settings.getnRowsScreen());
//this.keyboard.setDimensions(Settings.getKeyboardFirstCol(left), Settings.getKeyboardFirstRow(), Settings.getnColsKeyboard(), Settings.getnRowsKeyboard());
//this.cam.setDimensions(Settings.getCamFirstCol(left), Settings.getCamFirstRow(), Settings.getnColsCam(), Settings.getnRowsCam());
//this.cam.setPlayBar(Settings.getPlayBarCol(left) + allPurposeScore.getDelay());
//this.statusLine.setDimensions(Settings.getStatusFirstCol(), Settings.getStatusFirstRow(), Settings.getnColsStatus(), Settings.getnRowsStatus());
//this.myChordSymbolLine.setDimensions(Settings.getChordFirstCol(), Settings.getChordFirstRow(), Settings.getnColsChord(), Settings.getnRowsChord());
//this.allPurposeScore.setDimensions(Settings.getScoreFirstCol() + allPurposeScore.getDelay(), Settings.getScoreFirstRow(), Settings.getnColsScore(), Settings.getnRowsScore());
//this.allPurposeScore.setCurrentCol(Settings.getInitialCurrentCol(left) + allPurposeScore.getDelay());
//this.cam.reset();
//
        this.allPurposeScore.initOffscreen();
        this.myChordSymbolLine.initOffscreen();
        this.myLyrics.initOffscreen();
        Utilities.printOutWithPriority(false, "MyController::MyController(): offScreenWidth = "+this.allPurposeScore.getOffscreenImage().getWidth());
//        this.setScreenKeyboardRight(!left);
        //this.getUi().getPanel().repinta(true);
//        this.drawFull(true);
//        this.setNeedsDrawing(true);
//        ui.getPanel().repinta(true); // o ui.repaint();

//        System.out.println("MyController::Controller: Xilokey.width =" + this.keyboard.getKeyboard().get(10).getWidth());
        if (Settings.SHOW_DIMENSIONS) {
            System.out.println("Screen(w, h) = " + (int) Settings.getScreenWidth() + ", " + (int) Settings.getScreenHeight());
            System.out.println("Square(w, h) = " + (int) Settings.getSquareWidth() + ", " + (int) Settings.getSquareHeight());
            System.out.println(this.screen.showLayout(""));
        }
    }

    /**
     * [CA] Desfà l'últim event registrat a la pila undo. Usa
     * Refresca l'anacrusi i marca la vista per redibuixar. El redibuix ràpid
     * ({@code drawCurrentCamInOffscreen()}) el fa qui la crida:
     * {@code MyNewPanel.keyPressed} en rebre Ctrl+Z. <b>No</b> s'hi ha d'usar
     * {@code drawFullGridinOffscreen()}: és molt lent en partitures grans.
     * <p>
     * [EN] Undoes the last event recorded in the undo stack. Uses
     * Refreshes the anacrusis and flags the view for redrawing. The fast redraw
     * ({@code drawCurrentCamInOffscreen()}) is done by the caller:
     * {@code MyNewPanel.keyPressed} on Ctrl+Z. {@code drawFullGridinOffscreen()}
     * must <b>not</b> be used there: it is very slow on large scores.
     */
    public void undo() {
        pilaEvents.undo();
        if (pilaEvents.isUndoEmpty()) needsSaving = false;
        refreshAnacrusis();
        this.drawFull(true);
    }

    /**
     * [CA] Refà l'últim event desfet. Refresca l'anacrusi i marca la vista per
     * redibuixar; el redibuix el fa qui la crida, igual que a {@link #undo()}.
     * <p>
     * [EN] Redoes the last undone event. Updates anacrusis detection and redraws the view.
     */
    public void redo() {
        pilaEvents.redo();
        refreshAnacrusis();
        this.drawFull(true);
    }

    /**
     * [CA] Afegeix un event a la pila undo/redo.
     * <p>
     * [EN] Adds an event to the undo/redo stack.
     *
     * @param e [CA] l'event a afegir / [EN] the event to add
     */
    public void afegirEvent(Event e) {
        pilaEvents.afegirEvent(e);
    }

    /**
     * [CA] Redibuixa la franja d'acords al buffer offscreen i actualitza la vista.
     * <p>
     * [EN] Redraws the chord strip to the offscreen buffer and updates the view.
     */
    public void redrawChordLine() {
        myChordSymbolLine.setNeedsDrawing(true);
        myChordSymbolLine.drawFullChordLineInOffscreen();
        drawFull(true);
    }

    /**
     * [CA] Mostra un missatge flotant informatiu indicant que el porta-retalls
     * conté dades. Respecta {@code Settings.isTipsVisible()} automàticament.
     * <p>
     * [EN] Shows a floating informational tooltip indicating the clipboard contains
     * data. Respects {@code Settings.isTipsVisible()} automatically.
     */
    public void showClipboardTip() {
        showCenteredTip(I18n.t("clipboard.full.tip"));
    }

    /**
     * [CA] Tip del porta-retalls de la lletra. És un altre text perquè l'ordre
     * és l'invers del de les notes: allà primer es fa Ctrl-V i després es tria
     * el lloc; aquí el lloc es tria abans, amb Ctrl-clic.
     * <p>
     * [EN] Lyrics clipboard tip. A different text because the order is the
     * reverse of the notes one: there Ctrl-V comes first and the place after;
     * here the place is chosen first, with Ctrl-click.
     */
    public void showLyricsClipboardTip() {
        showCenteredTip(I18n.t("clipboard.lyrics.tip"));
    }

    /**
     * [CA] Mostra el missatge flotant que demana on s'ha d'enganxar. Es crida
     * des de {@link #startPaste()}, un cop el porta-retalls i el track de
     * destí ja estan resolts, i desapareix al primer clic.
     * <p>
     * [EN] Shows the floating message asking where to paste. Called from
     * {@link #startPaste()} once the clipboard and target track are resolved;
     * it disappears on the first click.
     */
    public void showPasteTip() {
        showCenteredTip(I18n.t("paste.clickToPlace.tip"));
    }

    /**
     * [CA] Mostra un tip centrat a sobre de la franja d'acords i el marca com
     * a visible, de manera que {@code onMouseMoved} no el tapi amb els tips
     * normals fins que l'usuari faci clic.
     * <p>
     * [EN] Shows a tooltip centred above the chord strip and marks it visible,
     * so that {@code onMouseMoved} does not replace it with the regular
     * tooltips until the user clicks.
     *
     * @param text [CA] Text ja traduït / [EN] Already translated text
     */
    private void showCenteredTip(String text) {
        double tipX = Settings.getScreenWidth() / 2.0;
        double tipY = Settings.getChordFirstRow() * Settings.getRowHeight() + 30;
        this.buttons.hideTip();
        this.buttons.showCustomTip(text, tipX, tipY);
        this.clipboardTipVisible = true;
        this.lastTipButton = -1;
    }

    public void clearClipboardTip() {
        if (clipboardTipVisible) {
            clipboardTipVisible = false;
            this.buttons.hideTip();
        }
    }

    /**
     * [CA] Indica si cal redibuixar la pantalla al proper tick de la UI.
     * <p>
     * [EN] Indicates whether the screen needs to be redrawn at the next UI tick.
     *
     * @return [CA] {@code true} si cal redibuixar / [EN] {@code true} if a redraw is needed
     */
    public boolean isNeedsDrawing() {
        return needsDrawing;
    }

    /**
     * [CA] Estableix si cal redibuixar la pantalla al proper tick de la UI.
     * <p>
     * [EN] Sets whether the screen needs to be redrawn at the next UI tick.
     *
     * @param needsDrawing [CA] {@code true} per forçar un redibuix / [EN] {@code true} to force a redraw
     */
    public void setNeedsDrawing(boolean needsDrawing) {
        this.needsDrawing = needsDrawing;
    }

    /**
     * [CA] Indica si l'aplicació es troba en mode d'impressió/exportació.
     * <p>
     * [EN] Indicates whether the application is in print/export mode.
     *
     * @return [CA] {@code true} si s'està imprimint / [EN] {@code true} if printing is active
     */
    public boolean isPrinting() {
        return printing;
    }

    /**
     * [CA] Activa o desactiva el mode d'impressió/exportació.
     * <p>
     * [EN] Activates or deactivates print/export mode.
     *
     * @param printing [CA] {@code true} per activar el mode impressió / [EN] {@code true} to activate print mode
     */
    public void setPrinting(boolean printing) {
        this.printing = printing;
    }

    
    /**
     * [CA] Configura una pista com a pista d'acords i l'afegeix al mixer. Assigna
     * el canal 15 i l'instrument d'acords per defecte.
     * <p>
     * [EN] Configures a track as the chord track and adds it to the mixer. Assigns
     * channel 15 and the default chord instrument.
     *
     * @param track [CA] pista a configurar / [EN] track to configure
     */
    public void addChordTrackAndInstrumentToMixer(MyTrack track) {
        // Mateix volum que les pistes de melodia. Era 63, i l'acompanyament
        // naixia a mitja veu sense que res ho digués.
        track.setVelocity(Settings.getDefaultVelocity());
        int canal = 15;
        track.afegirCanal(canal);
        track.setCurrentChannel(canal);
        track.setVisible(false);
        track.setAudible(true);
        int instr = SoundWithMidi.getChordInstrument();
        SoundWithMidi.assignInstToChannel(canal, instr);
        SoundWithMidi.runProgramChange(canal, instr);
        this.mixer.setChordTrack(track);
        this.mixer.setCurrentTrack(track.getId());
    }

    /**
     * [CA] Configura una pista com a pista de percussió i l'afegeix al mixer.
     * Assigna el canal 9 (canal MIDI de percussió general).
     * <p>
     * [EN] Configures a track as the drums track and adds it to the mixer. Assigns
     * channel 9 (General MIDI drums channel).
     *
     * @param track [CA] pista a configurar / [EN] track to configure
     */
    public void addDrumsTrackAndInstrumentToMixer(MyTrack track) {
        // La percussió es queda a 63: a volum ple tapa la melodia. Si es vol
        // igualar a la resta, canviar per Settings.getDefaultVelocity().
        track.setVelocity(63);
        int canal = 9;
        track.afegirCanal(canal);
        track.setCurrentChannel(canal);
        track.setVisible(true);
        track.setAudible(true);
        this.mixer.setDrumsTrack(track);
    }

    public void addTrackAndInstrumentToMixer(MyTrack track, int instr) {
        track.setVelocity(Settings.getDefaultVelocity());
        int canal = SoundWithMidi.getNextAvailableChannel();
        track.afegirCanal(canal);
        track.setCurrentChannel(canal);
        SoundWithMidi.assignInstToChannel(canal, instr);
        SoundWithMidi.runProgramChange(canal, instr);
        track.setAudible(true);
        track.setVisible(true);
        int offset = InstrumentRange.calcDisplayOffset(instr, ToneRange.getLowestMidi(), ToneRange.getHighestMidi());
        track.setDisplayOffset(offset);
        this.mixer.addTrack(track);
        this.mixer.setCurrentTrack(track.getId());
    }

    public final void setDefaultTrack() {
        this.mixer = new MyMixer(this);
        SoundWithMidi.resetChannels();
        MyTrack chordTr = new MyTrack(this.mixer.getChordTrackId(), this.mixer.getChordTrackName());
        this.addChordTrackAndInstrumentToMixer(chordTr);
        MyTrack track = new MyTrack(0, "Track 1");
        track.setIsNew(true);
        this.addTrackAndInstrumentToMixer(track, SoundWithMidi.getLeadInstrument());
        MyTrack drumsTr = new MyTrack(this.mixer.getDrumsTrackId(), this.mixer.getDrumsTrackName());
        this.addDrumsTrackAndInstrumentToMixer(drumsTr);
        this.mixer.setCurrentTrack(0);
    }

    public final void setScreenKeyboardRight(boolean right) { // false, left
        boolean left = !right;
        this.allPurposeScore.setUseScreenKeyboardRight(right);
        this.screen.setDimensions(0, 0, (int) Settings.getnColsScreen(), (int) Settings.getnRowsScreen());
        this.keyboard.setDimensions(Settings.getKeyboardFirstCol(left), Settings.getKeyboardFirstRow(), Settings.getnColsKeyboard(), Settings.getnRowsKeyboard());
        this.cam.setDimensions(Settings.getCamFirstCol(left), Settings.getCamFirstRow(), Settings.getnColsCam(), Settings.getnRowsCam());
        this.cam.setPlayBar(Settings.getPlayBarCol(left) + this.allPurposeScore.getDelay(left));
        this.allPurposeScore.setDimensions(Settings.getScoreFirstCol() + allPurposeScore.getDelay(left), Settings.getScoreFirstRow(), Settings.getnColsScore(), Settings.getnRowsScore());
        this.allPurposeScore.setCurrentCol(Settings.getInitialCurrentCol(left,allPurposeScore));
        Utilities.printOutWithPriority(false,"MyController::setScreenKeyboardRight() currentCol = "+this.allPurposeScore.getCurrentCol());
        this.statusLine.setDimensions(Settings.getStatusFirstCol(), Settings.getStatusFirstRow(), Settings.getnColsStatus(), Settings.getnRowsStatus());
        // Chord i lyrics sempre dins la càmera (firstCol=0 relatiu a cam), nColsCam columnes.
        this.myChordSymbolLine.setDimensions(Settings.getChordFirstCol(), Settings.getChordFirstRow(), Settings.getnColsChord(), Settings.getnRowsChord());
        this.myLyrics.setDimensions(Settings.getLyricsFirstCol(), Settings.getLyricsFirstRow(), Settings.getnColsLyrics(), Settings.getnRowsLyrics());
        this.cam.reset();
        if (Settings.SHOW_DIMENSIONS) {
            System.out.println("Screen(w,h) = " + Settings.getScreenWidth() + ", " + Settings.getScreenHeight());
            System.out.println("Square(w,h) = " + (int) Settings.getSquareWidth() + ", " + (int) Settings.getSquareHeight());
            System.out.println(this.screen.showLayout(""));
        }
        //this.drawFull(true);
    }

    private void showExerciseList() {
        System.out.println("\nExercise List:");
        for (String label : this.exerciseList.getExerciseLabelList()) {
            if (label.equals(allPurposeScore.getLabel())) {
                System.out.print("> ");
            }
            System.out.println(label + "\t");// + ex.getDescription()
        }
    }

    /**
     * [CA] Durant la reproducció, mira quines cel·les coincideixen amb el
     * playbar i les toca.
     * <p>
     * [EN] During playback, checks which grid cells collide with the playbar and
     * plays them.
     *
     * @return [CA] cert si s'ha tocat alguna nota / [EN] true if any note was played
     */
    public boolean playScoreColAtPlayBar() {
//        System.out.println("MyController::entering PlayScoreColAtPlayBar");
        int camPBar = cam.getPlayBar();
        int col = allPurposeScore.getScoreCol(camPBar);
        boolean played = allPurposeScore.playScoreCol(col);
        return played;
    }

    public boolean update() {
        boolean modified = this.mixer.isModified() || this.needsDrawing;
        this.mixer.setModified(false);

        if (this.buttons.isModified()) {
            modified = true;
            this.updateTextOfButtons();
            this.buttons.setModified(false);
        }
//        if (this.cam.isPlaying()) {
//            if (this.cam.checkTick()) {
////                SwingUtilities.invokeLater(() -> {
//                if (this.playScoreColAtPlayBar()) {
//                    cam.updateCurrentCol();
////                        System.out.println("MyController::update(): currentCol updated");
//                    this.updateTextOfButtons();
////                        System.out.println("MyController::update(): TextOfButtons updated");
//                    modified = true;
//                }
////                });
//                
//            }
//            modified = true;
//        }
        return modified; // Si modified, repinta
    }
    
        ///**
         //* Updates position of everything that moves (the camera).
         //*
         //* @return true if there have been changes.
         //*/
        //    public boolean old_update() {
        //        boolean modified = false;
        //        modified = this.mixer.isModified();
        //        this.mixer.setModified(false);
        //        if (this.cam.isPlaying()) {
        ////            System.out.println("MyController::update(): cam.isPlaying = true");
        //            if (this.cam.checkTick()) { // { // Timing inside
        ////            while (!this.cam.checkTick()); // { // Timing inside
        ////            if (true) { // Timing inside
        //                System.out.println("MyController::update(): playAtBeat. Thread = " + Thread.currentThread());
        //                this.getKeyboard().playAtBeat(20);
//                SwingUtilities.invokeLater(() -> {
//                    if (this.playScoreColAtPlayBar()) {
//                        cam.updateCurrentCol();
////                        System.out.println("MyController::update(): currentCol updated");
////                        System.out.println("MyController::update(): TextOfButtons updated");
//                    } else {
//                        this.stop();
//                        this.buttons.stopPlayButton();
//                    }
//                    this.updateTextOfButtons();
//                });
//            }
//        }
//        // }
//        if (this.buttons.isModified()) {
//            modified = true;
//            this.updateTextOfButtons();
//            this.buttons.setModified(false);
//        }
////        System.out.println("MyController::leaving update() with mofified = "+modified);
//        return modified;
//    }
//
///**
//* During playing, checks which SquareGrid's collide with the playBar and
//* plays them.
//*
//* @return
//*/
//    public boolean playScoreColAtPlayBar() {
////        System.out.println("MyController::entering PlayScoreColAtPlayBar");
//        int camPBar = cam.getPlayBar();
//        int col = allPurposeScore.getScoreCol(camPBar);
//        boolean played = allPurposeScore.playScoreCol(col);
////        System.out.println("MyController::leaving PlayScoreColAtPlayBar, played = "+played);
//        return played;
//    }
    
    private int count3 = 1;

    /**
     * Draws the current image at each ui repaint.
     *
     * @param g [CA] context gràfic on dibuixar / [EN] graphics context to draw on
     */
    /**
     * [CA] On comencen i quant fan les caixes del costat del teclat (marques, acords i
     * lletra): <b>sempre amb el mateix límit que la barra de compàs inicial</b>. Amb el
     * teclat a l'esquerra, les caixes van de 0 fins al primer píxel de la càmera
     * ({@code floor} de la seva posició X, que és on es dibuixa la barra); així la vora
     * dreta de la caixa queda tapada per la barra i no es veu mai una línia a la
     * seva dreta, sigui quin sigui el compàs o el nombre de compassos per pantalla. Abans
     * l'amplada era {@code ceil(nColsTeclat * colWidth)} (i el marc hi afegia un píxel
     * més), que sobresortia fins a 2-3 píxels quan l'amplada de columna no és entera.
     * <p>
     * [EN] Where the boxes beside the keyboard start and how wide they are: always
     * ending exactly at the initial bar, whatever the time signature or measures per
     * screen.
     *
     * @return {@code {x, amplada}} en píxels
     */
    private int[] keyboardBoxSpan() {
        boolean right = allPurposeScore != null && allPurposeScore.isUseScreenKeyboardRight();
        int camLeft = (int) Math.floor(cam.getScreenPosX());
        if (!right) {
            return new int[] {0, camLeft};
        }
        int camRight = (int) Math.floor(cam.getScreenPosX() + cam.getWidth());
        int kw = (int) Math.ceil(Settings.getnColsKeyboard() * Settings.getColWidth());
        return new int[] {camRight, kw};
    }

    /**
     * Fills the keyboard-column areas of the chord and lyrics strips with
     * white, and draws a vertical separator line at the camera left edge for
     * each strip. Called at the start of redraw(), before screen.draw().
     */
    private void drawStripsBackground(Graphics2D g) {
        double rowH   = Settings.getRowHeight();
        double keyW   = Settings.getnColsKeyboard() * Settings.getColWidth();
        double camW   = Settings.getnColsCam()      * Settings.getColWidth();
        boolean right = allPurposeScore != null && allPurposeScore.isUseScreenKeyboardRight();

        int chordY  = (int) Math.round(Settings.getChordFirstRow()  * rowH);
        int chordH  = (int) Math.round(Settings.getnRowsChord()     * rowH);
        int lyricsY = (int) Math.round(Settings.getLyricsFirstRow() * rowH);
        int lyricsH = (int) Math.round(Settings.getnRowsLyrics()    * rowH);
        int[] span  = keyboardBoxSpan();
        int kx      = span[0];                              // x on comença la zona del keyboard
        int kw      = span[1];

        // Les dues caixes del costat del teclat, cadascuna amb el seu fons i el seu
        // marc (del tema). El marc ja fa de línia separadora de la càmera.
        // La caixa d'Acords es parteix en dues: a dalt la de les marques (Tò, Tempo,
        // Vol), de l'alçada del carril, i a sota la dels acords.
        int laneH = Settings.getMarksLaneHeight();
        DrawKit.caixaDeFranja(g, kx, chordY,         kw, laneH,          DrawKit.Caixa.ACORDS);
        DrawKit.caixaDeFranja(g, kx, chordY + laneH, kw, chordH - laneH, DrawKit.Caixa.ACORDS);
        DrawKit.caixaDeFranja(g, kx, lyricsY, kw, lyricsH, DrawKit.Caixa.LLETRA);

        // Labels: vertically centered, aligned with keyboard zone
        java.awt.FontMetrics fm = g.getFontMetrics();
        int lineH  = fm.getAscent() + fm.getDescent();
        int margin = (int) Math.max(4, Settings.getColWidth());
        int labelX = kx + margin;
        // Una mica més d'aire per dalt dels títols de les caixes d'Acords i de Lletra
        int topAir = margin + (int) Math.max(3, Math.round(rowH * 0.25));

        // Etiqueta de la caixa de marques, centrada en vertical dins del carril
        // El títol és llarg («Tò; Tempo; Vol; Instrument»): si no cap a la caixa, s'encongeix.
        String marksText = I18n.t("myChordSymbolLine.marksLabel");
        java.awt.Font fontBase = g.getFont();
        int availMarks = kw - (labelX - kx) - margin / 2;
        float sz = fontBase.getSize2D();
        while (sz > 7f && g.getFontMetrics().stringWidth(marksText) > availMarks) {
            sz -= 0.5f;
            g.setFont(fontBase.deriveFont(sz));
        }
        java.awt.FontMetrics fmM = g.getFontMetrics();
        DrawKit.rotulDeFranja(g, marksText, labelX,
                chordY + (laneH + fmM.getAscent() + fmM.getDescent()) / 2 - fmM.getDescent());
        g.setFont(fontBase);

        // "Acords" label at top of chord strip (just below the marks box)
        int acordsY = chordY + laneH + topAir + fm.getAscent();
        String acordsText = I18n.t("myChordSymbolLine.label");
        DrawKit.rotulDeFranja(g, acordsText, labelX, acordsY);

        // Botó de format: a la mateixa fila que el títol, just després de la paraula
        String fmtLabel = dodecagraphone.model.chord.ChordSymbols.formatLabel(
                myChordSymbolLine.getDisplayFormat());
        int btnPad = 2;
        int btnW = fm.stringWidth(fmtLabel) + 2 * btnPad;
        int btnH = lineH + 2 * btnPad;
        // El botó de format, més a la dreta del títol (sense sortir de la caixa)
        int btnX = Math.min(labelX + fm.stringWidth(acordsText) + 3 * margin, kx + kw - btnW - margin);
        int btnY = acordsY - fm.getAscent() - btnPad;
        DrawKit.botoDeFormat(g, fmtLabel, btnX, btnY, btnW, btnH,
                btnX + btnPad, btnY + btnPad + fm.getAscent());

        // Títol de la caixa de lletra: a dalt, amb el mateix aire que el títol d'Acords
        DrawKit.rotulDeFranja(g, I18n.t("myLyrics.label"),
                labelX,
                lyricsY + topAir + fm.getAscent());

        // Botó de la volta o l'estrofa que es veu: a la fila del títol, amb el triangle
        // de desplegable. Si no hi cap sencer, la lletra s'encongeix.
        String volta = RepeatMenu.rotulDeLletra(this);
        int tri = DrawKit.mitjaAmpladaDeTrianglet();
        int bx = labelX + fm.stringWidth(I18n.t("myLyrics.label")) + 2 * margin;
        float mida = fontBase.getSize2D();
        while (mida > 7f && bx + fm.stringWidth(volta) + 4 * btnPad + 2 * tri > kx + kw - margin / 2) {
            mida -= 0.5f;
            g.setFont(fontBase.deriveFont(mida));
            fm = g.getFontMetrics();
        }
        int bw = fm.stringWidth(volta) + 5 * btnPad + 2 * tri + 2;
        int by = lyricsY + topAir - btnPad;
        int baseline = by + (btnH + fm.getAscent() - fm.getDescent()) / 2;
        DrawKit.botoDeFormat(g, volta, bx, by, bw, btnH, bx + 2 * btnPad, baseline);
        DrawKit.triangletDAtac(g, bx + bw - 2 * btnPad - tri, by + (btnH + DrawKit.alcadaDeTrianglet()) / 2);
        g.setFont(fontBase);
    }

    /** [CA] Cert si el punt és a la caixa de la lletra, al costat del teclat. / [EN] True inside the lyrics box. */
    private boolean isLyricsBox(double posX, double posY) {
        double rowH = Settings.getRowHeight();
        int[] span = keyboardBoxSpan();
        double y = Settings.getLyricsFirstRow() * rowH;
        return posX >= span[0] && posX < span[0] + span[1] && posY >= y && posY < y + Settings.getnRowsLyrics() * rowH;
    }

    /**
     * El marc de les caixes d'Acords i de Lletra. Va per separat del fons i es
     * dibuixa al final: les tecles del teclat toquen les caixes, i si el marc
     * anés amb el fons les tecles en taparien el costat de baix o de dalt.
     */
    private void drawStripsFrames(Graphics2D g) {
        double rowH   = Settings.getRowHeight();
        double keyW   = Settings.getnColsKeyboard() * Settings.getColWidth();
        double camW   = Settings.getnColsCam()      * Settings.getColWidth();
        boolean right = allPurposeScore != null && allPurposeScore.isUseScreenKeyboardRight();
        int[] span = keyboardBoxSpan();
        int kx = span[0];
        int kw = span[1];
        int chordTop = (int) Math.round(Settings.getChordFirstRow() * rowH);
        int laneH = Settings.getMarksLaneHeight();
        DrawKit.margeDeCaixa(g, kx, chordTop, kw, laneH);
        DrawKit.margeDeCaixa(g, kx, chordTop + laneH,
                kw, (int) Math.round(Settings.getnRowsChord() * rowH) - laneH);
        DrawKit.margeDeCaixa(g, kx, (int) Math.round(Settings.getLyricsFirstRow() * rowH),
                kw, (int) Math.round(Settings.getnRowsLyrics() * rowH));
    }

    /**
     * [CA] El text del botó de volum: el valor (0–127) i, entre parèntesis, el matís
     * tal com surt a la marca de la franja ({@code 127 (ff)}, {@code 80 (mf)}).
     * [EN] Volume button text: the value plus, in brackets, the dynamic marking
     * shown on the mark.
     */
    private static String volumeButtonText(int velocity) {
        return velocity + " (" + MyChordSymbolLine.dynamicText(velocity) + ")";
    }

    /**
     * [CA] Cert si el punt és dins de la <b>franja de marques</b> (tonalitat, tempo i
     * volum): la banda de dalt de la franja d'acords, tant la caixa «Tò; Tempo; Vol» del
     * costat del teclat com la part de la càmera. Aquesta franja <b>no admet acords</b>:
     * un clic en un lloc buit s'ignora (no obre el diàleg d'acords). Sí que es poden
     * <b>seleccionar, editar (doble clic) i esborrar (Supr) les marques</b> clicant-hi,
     * com sempre. Té el seu tip, general o el de la marca sota el cursor.
     * [EN] True if the point is inside the marks lane. The lane accepts no chords: a
     * click on an empty spot is ignored; the marks themselves can be selected, edited
     * (double click) and deleted (Del) by clicking them.
     */
    private boolean isMarksLaneArea(double posX, double posY) {
        double rowH   = Settings.getRowHeight();
        double totalW = (Settings.getnColsKeyboard() + Settings.getnColsCam()) * Settings.getColWidth();
        double top    = Settings.getChordFirstRow() * rowH;
        return posX >= 0 && posX < totalW
                && posY >= top && posY < top + Settings.getMarksLaneHeight();
    }

    private boolean isChordFormatButtonClick(double posX, double posY) {
        double rowH   = Settings.getRowHeight();
        double keyW   = Settings.getnColsKeyboard() * Settings.getColWidth();
        boolean right = allPurposeScore != null && allPurposeScore.isUseScreenKeyboardRight();
        double kx     = right ? Settings.getnColsCam() * Settings.getColWidth() : 0;
        double laneH  = Settings.getMarksLaneHeight();
        double chordY = Settings.getChordFirstRow()  * rowH + laneH;   // la caixa d'Acords, sota la de marques
        double chordH = Settings.getnRowsChord()     * rowH - laneH;
        return posX >= kx && posX < kx + keyW && posY >= chordY && posY < chordY + chordH;
    }

    public void redraw(Graphics2D g) {
        // Auto-correct if panel size diverges from Settings (e.g. maximize without componentResized)
        int pw = getUi().getPanel().getWidth();
        int ph = getUi().getPanel().getHeight();
        if (pw > 0 && ph > 0
                && (Math.abs(pw - (int) Settings.getScreenWidth())  > 1
                 || Math.abs(ph - (int) Settings.getScreenHeight()) > 1)) {
            Settings.setScreenPixelDimensions(pw, ph);
            onScreenResizedQuick();
        }

        // rowHeight (no squareHeight) perquè botons i franges no s'adapten a nRowsSquare
        int fontSize = DrawKit.midaDeLletraDeInterficie(Settings.getRowHeight());

        // Sempre blit·ejem el buffer offscreen (ja actualitzat) a la pantalla.
        // needsDrawing controlava si es dibuixava, però això deixava la pantalla
        // en blanc en restaurar la finestra o obrir diàlegs (OS repaint sense
        // que needsDrawing fos true). El buffer offscreen és barat de copiar.
        Utilities.printOutWithPriority(5, "MyController::redraw: count = " + count3++);
        DrawKit.fonsDePantalla(g, pw, ph, fontSize);
        drawStripsBackground(g);
        this.screen.draw(g);
        drawStripsFrames(g);
        this.setNeedsDrawing(false);
//        aux++;
        //System.out.flush();
//       }
//        doRedraw = false;

//        this.allPurposeScore.draw(g, this.cam);
//        this.xiloKeyboard.draw(g);
//        this.updateButtonsText();
//        this.buttons.draw(g);
//        // Draw camera rect
//        if (false) {
//            g.setColor(Color.magenta);
//            Rectangle camRect = Camera.rect;
//            System.out.println(camRect.x);
//            g.fillRect((int) camRect.x + 8 * Layout.getGridSquareWidth() + Layout.getKeyboardStripWidth(), (int) camRect.y + Layout.getGridSquareHeight(), (int) camRect.w, (int) camRect.h - Layout.getGridSquareHeight());
//        }
    }

    public MouseSequence getMouseSequence() {
        return mouseSequence;
    }

    public MyAllPurposeScore getAllPurposeScore() {
        return allPurposeScore;
    }

    public boolean isTurningOn() {
        return turningOn;
    }

    public MyUserInterface getUi() {
        return ui;
    }

    public MyScreen getScreen() {
        return screen;
    }

    public final void setAllPurposeScore(MyAllPurposeScore allPurposeScore) {
        this.allPurposeScore = allPurposeScore;
    }

    public MyExercise getCurrentExercise() {
        return allPurposeScore;
    }

    public void setMixer(MyMixer mixer) {
        this.mixer = mixer;
    }

    public MyMixer getMixer() {
        return mixer;
    }

    public String getCurrentMidiFile() {
        return currentMidiFile;
    }

    public void setCurrentMidiFile(String currentMidiFile) {
        this.currentMidiFile = currentMidiFile;
    }

    public MyCamera getCam() {
        return cam;
    }

    public MyLyrics getMyLyrics() {
        return myLyrics;
    }

    public MyChordSymbolLine getMyChordSymbolLine() {
        return myChordSymbolLine;
    }

    public MyButtonPanel getButtons() {
        return buttons;
    }

    public MyXiloKeyboard getKeyboard() {
        return keyboard;
    }

    public MyStatusLine getStatusLine() {
        return this.statusLine;
    }

    public void toggle(int keyId, int col) { 
        int wasChannel = -1;
        int wasTrack = -1;
        int wasVelocity = 0;
        boolean wasVisible = false;
        boolean wasMutted = false;
        boolean wasLinked = false;
        boolean wasDotted = false;

        MyGridSquare square = this.getAllPurposeScore().getGridSquare(keyId, col);
        if (square!=null && square.isSqVisible()) {
            MyTrack tr = this.getMixer().getCurrentTrack();
            tr.oneNoteLess();
            MyGridSquare.SubSquare note = this.getAllPurposeScore().removeNoteFromSquare(keyId,col,this.getMixer().getCurrentChannelOfCurrentTrack(),
                    this.getMixer().getCurrentTrackId());
            wasChannel = this.getMixer().getCurrentChannelOfCurrentTrack();
            wasTrack = this.getMixer().getCurrentTrackId();
            wasVelocity = note.getVelocity();
            wasVisible = note.isVisible();
            wasMutted = !note.isAudible();
            wasLinked = note.isLinked();
            wasDotted = tr.isDotted();
            this.turningOn = false; // Subsequent dragging will setPressed rows off
            MyGridSquare nextSq = square.next();
            if (nextSq != null && nextSq.isSqVisible()) {
                nextSq.unlinkNote(this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId(), SoundWithMidi.getCurrentKeyboardVelocity(),
                        false, false, false, this.mixer.getCurrentTrack().isDotted());
            }
            removeOrphanLyric(col, wasTrack, null);   // aquest camí no té undo
        } else {
            MyTrack tr = this.getMixer().getCurrentTrack();
            if (tr == null) {
                this.setDefaultTrack();
                tr = this.getMixer().getCurrentTrack();
            }
            tr.oneNoteMore();
            square = this.allPurposeScore.addNoteToSquare(keyId,col,1,Settings.getnRowsSquare(),(MyComponent) allPurposeScore,this,allPurposeScore,this.getCam(),
                    this.getMixer().getCurrentChannelOfCurrentTrack(),
                    this.getMixer().getCurrentTrackId(),
                    this.getMixer().getCurrentTrack().getVelocity(), true, false, true,
                    this.getMixer().getCurrentTrack().isDotted());
            //square = this.getAllPurposeScore().getGridSquare(keyId, col);
            this.turningOn = true; // Subsequent dragging will setPressed rows on
            if (col + 1 > this.allPurposeScore.getLastColWritten())
                this.allPurposeScore.setLastColWritten(col + 1);
        }
        square.updateState();
        if (this.allPurposeScore.isNotNullAndVisible(keyId, col)) {
            firstNote = this.allPurposeScore.getGrid()[keyId][col];
            lastNote = this.allPurposeScore.getGrid()[keyId][col];
//                MyTrack tr = this.mixer.getCurrentTrack();
//                firstNote.addNote(this.mixer.getCurrentChannelOfCurrentTrack(),this.mixer.getCurrentTrackId(), 
//                        this.mixer.getCurrentTrack().getVelocity(), true, false, true, this.mixer.getCurrentTrack().isDotted());
            MyGridSquare sq = this.allPurposeScore.getGrid()[keyId][col];
            mouseSequence.addChange(
                    sq,
                    true,
                    this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId(),
                    this.mixer.getCurrentTrack().getVelocity(), sq.isSqVisible(), 
                    !sq.isSq_is_audible(),sq.isSq_is_linked(), this.mixer.getCurrentTrack().isDotted()
            );
        } else {
//                this.allPurposeScore.getGrid()[row][col].removeNote(this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId());
            mouseSequence.addChange(
                    square, // this.allPurposeScore.getGrid()[keyId][col] <- is null
                    false,
                    wasChannel, wasTrack,
                    wasVelocity, wasVisible, wasMutted, wasLinked, wasDotted
            );
        }
    }

    // ── MOVE helpers ────────────────────────────────────────────────────────────

    /**
     * [CA] Primera columna de la nota del track ACTUAL que passa per (row, col).
     * Camina cap a l'esquerra mentre la cel·la sigui una continuació d'aquell
     * track. Abans es feia amb {@code isSq_is_linked()}, que és un AND sobre
     * totes les pistes visibles: amb notes d'altres pistes solapades a la
     * mateixa altura, la cerca s'aturava massa aviat (s'agafava mitja nota) o
     * seguia per columnes on el track actual no hi té res (s'agafava de més).
     * <p>
     * [EN] First column of the CURRENT track's note passing through (row, col).
     * Walks left while the cell is a continuation of that track. It used to use
     * {@code isSq_is_linked()}, an AND over all visible tracks: with other
     * tracks' notes overlapping at the same pitch, the search stopped too early
     * (half a note was grabbed) or ran on through columns where the current
     * track has nothing (too much was grabbed).
     *
     * @param row [CA] fila / [EN] row
     * @param col [CA] columna de partida / [EN] starting column
     * @return [CA] columna del cap de la nota / [EN] column of the note head
     */
    private int findNoteHeadCol(int row, int col) {
        int h = col;
        // isCurrentTrackNoteLinked ja és fals si el track no hi té nota, de
        // manera que també cobreix la comprovació de visibilitat.
        while (h > 0 && isCurrentTrackNoteLinked(this.allPurposeScore.getGridSquare(row, h))) {
            h--;
        }
        return h;
    }

    /**
     * [CA] Última columna de la nota del track ACTUAL que passa per (row, col).
     * Mateix criteri per pista que {@link #findNoteHeadCol(int, int)}.
     * <p>
     * [EN] Last column of the CURRENT track's note passing through (row, col).
     * Same per-track criterion as {@link #findNoteHeadCol(int, int)}.
     *
     * @param row [CA] fila / [EN] row
     * @param col [CA] columna de partida / [EN] starting column
     * @return [CA] columna de la cua de la nota / [EN] column of the note tail
     */
    private int findNoteTailCol(int row, int col) {
        int t = col;
        int lastCol = this.allPurposeScore.getNumCols() - 1;
        while (t < lastCol
                && isCurrentTrackNoteLinked(this.allPurposeScore.getGridSquare(row, t + 1))) {
            t++;
        }
        return t;
    }

    private void captureNoteData(int row, int headCol, int length, int ch, int tr) {
        moveVelocities = new int[length];
        moveVisibles   = new boolean[length];
        moveMuteds     = new boolean[length];
        moveLinkeds    = new boolean[length];
        moveDotted = this.mixer.getCurrentTrack().isDotted();
        for (int i = 0; i < length; i++) {
            MyGridSquare sq = this.allPurposeScore.getGridSquare(row, headCol + i);
            if (sq != null) {
                for (MyGridSquare.SubSquare sub : sq.getPoliNotes()) {
                    if (sub.getChannel() == ch && sub.getTrack() == tr) {
                        moveVelocities[i] = sub.getVelocity();
                        moveVisibles[i]   = sub.isVisible();
                        moveMuteds[i]     = !sub.isAudible();
                        moveLinkeds[i]    = sub.isLinked();
                        break;
                    }
                }
            }
        }
    }

    /** Remove the live (temp) note from the grid without recording in mouseSequence. */
    private void removeTempNote(int row, int headCol) {
        for (int i = moveNoteLength - 1; i >= 0; i--) {
            this.allPurposeScore.removeNoteFromSquare(row, headCol + i, moveCh, moveTr);
            MyGridSquare sq = this.allPurposeScore.getGridSquare(row, headCol + i);
            if (sq != null) sq.updateState();
        }
    }

    /** Place the live (temp) note at the grid without recording in mouseSequence. */
    private void placeTempNote(int row, int headCol) {
        int gridWidth = this.allPurposeScore.getGrid()[row].length;
        for (int i = 0; i < moveNoteLength; i++) {
            int c = headCol + i;
            if (c < 0 || c >= gridWidth) continue;
            MyGridSquare sq = this.allPurposeScore.addNoteToSquare(
                    row, c, 1, Settings.getnRowsSquare(),
                    (MyComponent) allPurposeScore, this, allPurposeScore, this.getCam(),
                    moveCh, moveTr, moveVelocities[i], moveVisibles[i], moveMuteds[i], moveLinkeds[i], moveDotted);
            sq.updateState();
        }
        int lastC = headCol + moveNoteLength - 1;
        if (lastC + 1 > this.allPurposeScore.getLastColWritten())
            this.allPurposeScore.setLastColWritten(lastC + 1);
    }

    // ── END MOVE helpers ─────────────────────────────────────────────────────────

    // ── Selection overlay getters (read by MyGridScore) ──────────────────────────

    /**
     * [CA] Porta-retalls de la lletra, independent del de les notes. Els
     * desplaçaments de columna són relatius a la primera columna de la selecció
     * d'origen, igual que a {@code clipboardLyrics}.
     * <p>
     * [EN] Lyrics clipboard, independent from the notes one. Column offsets are
     * relative to the first column of the source selection, as in
     * {@code clipboardLyrics}.
     */
    private List<ClipLyric> lyricsClipboard = new ArrayList<>();

    /**
     * [CA] Ctrl+C sobre una selecció de la franja de lletra. Torna <b>fals</b>
     * si no n'hi ha cap, i aleshores qui crida ha de provar la còpia de notes:
     * les dues dreceres són les mateixes i qui decideix és on hi ha la selecció.
     * <p>
     * [EN] Ctrl+C over a lyrics selection. Returns <b>false</b> when there is
     * none, so the caller falls back to the note copy: both share the shortcut
     * and what decides is where the selection is.
     *
     * @return [CA] cert si l'ha copiada / [EN] true when it copied
     */
    public boolean copyLyricsSelection() {
        if (!myLyrics.isSelectionActive()) return false;
        int c1 = myLyrics.getSelFirstCol();
        int c2 = myLyrics.getSelLastCol();
        int tr = myLyrics.getSelTrack();
        lyricsClipboard = new ArrayList<>();
        for (MyLyrics.LyricSegment seg : myLyrics.getSegmentsInRange(tr, c1, c2)) {
            lyricsClipboard.add(new ClipLyric(seg.col - c1, tr, seg.text));
        }
        return true;
    }

    /**
     * [CA] Ctrl+X sobre una selecció de la franja de lletra: copia i esborra, en
     * un sol pas d'undo ({@code MouseSequence}, que ja sap desfer i refer canvis
     * de lletra).
     * <p>
     * [EN] Ctrl+X over a lyrics selection: copies and deletes, as a single undo
     * step ({@code MouseSequence}, which already knows how to undo and redo
     * lyric changes).
     *
     * @return [CA] cert si l'ha retallada / [EN] true when it cut
     */
    public boolean cutLyricsSelection() {
        if (!copyLyricsSelection()) return false;
        int c1 = myLyrics.getSelFirstCol();
        int tr = myLyrics.getSelTrack();
        MouseSequence seq = new MouseSequence(this);
        for (ClipLyric cl : lyricsClipboard) {
            int col = c1 + cl.colOffset;
            String existing = myLyrics.getLyric(col, tr);
            if (existing != null) {
                seq.addLyricRemove(col, tr, existing);
                myLyrics.removeLyric(col, tr);
            }
        }
        if (!seq.isEmpty()) {
            afegirEvent(seq);
            this.needsSaving = true;
        }
        myLyrics.clearSelection();
        myLyrics.setNeedsDrawing(true);
        myLyrics.drawFullLyricsInOffscreen();
        return true;
    }

    /**
     * [CA] Ctrl+V de la lletra: enganxa a la columna on s'hagi fet l'últim
     * Ctrl+clic a la franja, conservant les distàncies entre paraules. La pista
     * de destinació és la de la selecció, o sigui la que s'està veient: copiar
     * d'una pista i enganxar a una altra és canviar de pista entremig.
     * <p>
     * [EN] Lyrics Ctrl+V: pastes at the column of the last Ctrl+click on the
     * strip, keeping the distances between words. The target track is the
     * selection's, that is, the one on display.
     * <p>
     * [CA] Sense cap punt marcat torna <b>fals</b>, i qui crida acaba a
     * {@link #pasteWithoutPoint()}, que demana el Ctrl+clic.
     * <p>
     * [EN] With no point marked it returns <b>false</b> and the caller ends at
     * {@link #pasteWithoutPoint()}, which asks for the Ctrl+click.
     *
     * @return [CA] cert si ha enganxat / [EN] true when it pasted
     */
    public boolean pasteLyricsSelection() {
        if (lyricsClipboard.isEmpty() || !myLyrics.isSelectionActive()) return false;
        int anchorCol = myLyrics.getSelFirstCol();
        int tr = myLyrics.getSelTrack();
        List<ClipLyric> newLyrics = new ArrayList<>();
        List<ClipLyric> oldLyrics = new ArrayList<>();
        int numCols = this.allPurposeScore.getNumCols();
        for (ClipLyric cl : lyricsClipboard) {
            int col = anchorCol + cl.colOffset;
            if (col < 0 || col >= numCols) continue;
            String oldText = myLyrics.getLyric(col, tr);
            if (oldText != null) oldLyrics.add(new ClipLyric(col - anchorCol, tr, oldText));
            myLyrics.setLyric(col, tr, cl.text);
            newLyrics.add(new ClipLyric(col - anchorCol, tr, cl.text));
        }
        if (!newLyrics.isEmpty() || !oldLyrics.isEmpty()) {
            afegirEvent(new PasteEvent(this, new ArrayList<>(), 0, anchorCol, -1, -1, false,
                    new java.util.HashMap<>(), new java.util.HashMap<>(), newLyrics, oldLyrics));
            this.needsSaving = true;
        }
        myLyrics.clearSelection();
        myLyrics.setNeedsDrawing(true);
        myLyrics.drawFullLyricsInOffscreen();
        return true;
    }

    public boolean isSelectionActive() { return selectionActive; }
    public void clearSelection() {
        selectionActive = false;
        clearMarkSelection();
    }
    public int getSelStartRow()        { return selStartRow; }
    public int getSelStartCol()        { return selStartCol; }
    public int getSelEndRow()          { return selEndRow; }
    public int getSelEndCol()          { return selEndCol; }

    // ── Selecció de marca de canvi (llegida per MyChordSymbolLine) ───────────────

    /** @return columna de la marca de canvi seleccionada, o -1 si no n'hi ha cap */
    public int getSelectedMarkCol() { return selectedMarkCol; }

    /** @return tipus de la marca de canvi seleccionada, o null si no n'hi ha cap */
    public MyChordSymbolLine.MarkKind getSelectedMarkKind() { return selectedMarkKind; }

    /** [CA] La marca de repetició seleccionada, o {@code null}. / [EN] The selected repeat mark, or null. */
    public String getSelectedMarkToken() { return selectedMarkToken; }

    /**
     * [CA] Deselecciona la marca de canvi, si n'hi havia cap, i redibuixa la
     * franja d'acords perquè el ressaltat desaparegui.
     * <p>
     * [EN] Deselects the change mark, if any, and redraws the chord strip so
     * the highlight disappears.
     */
    public void clearMarkSelection() {
        if (selectedMarkCol == -1 && selectedMarkKind == null) return;
        selectedMarkCol  = -1;
        selectedMarkKind = null;
        selectedMarkToken = null;
        redrawChordLine();
    }

    // ── Copy / Cut / Paste ───────────────────────────────────────────────────────

    /** Copies notes in the current selection to the clipboard. Asks if all tracks or current only. */
    public void copySelection() {
        if (!selectionActive) return;
        int r1 = Math.min(selStartRow, selEndRow);
        int r2 = Math.max(selStartRow, selEndRow);
        int c1 = Math.min(selStartCol, selEndCol);
        int c2 = Math.max(selStartCol, selEndCol);
        long activeTracks = mixer.getTracks().stream().filter(t -> !t.isDeleted()).count();
        if (activeTracks > 1) {
            int res = MyDialogs.demanaConfirmacio(
                    I18n.t("copy.allTracks.confirm"), I18n.t("copy.allTracks.title"));
            clipboardMultiTrack = (res == javax.swing.JOptionPane.YES_OPTION);
        } else {
            clipboardMultiTrack = false;
        }
        // Copia accords i lletres si el track actual és el chord track o si és multi-track
        clipboardChords = new ArrayList<>();
        clipboardLyrics = new ArrayList<>();
        boolean includeChords = clipboardMultiTrack
                || this.mixer.getCurrentTrackId() == this.mixer.getChordTrackId();
        if (includeChords) {
            for (Map.Entry<Integer, Chord> entry : allPurposeScore.getChordSimbolLine().entrySet()) {
                int col = entry.getKey();
                if (col >= c1 && col <= c2) {
                    clipboardChords.add(new ClipChord(col - c1, entry.getValue()));
                }
            }
            // Copia lletres de tots els tracks de la zona seleccionada
            for (Map.Entry<Integer, List<MyLyrics.LyricSegment>> entry
                    : myLyrics.getLyricsByTrack().entrySet()) {
                int trackId = entry.getKey();
                for (MyLyrics.LyricSegment seg : entry.getValue()) {
                    if (seg.col >= c1 && seg.col <= c2) {
                        clipboardLyrics.add(new ClipLyric(seg.col - c1, trackId, seg.text));
                    }
                }
            }
        }
        clipboard = new ArrayList<>();
        if (clipboardMultiTrack) {
            for (int row = r1; row <= r2; row++) {
                for (int col = c1; col <= c2; col++) {
                    MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                    if (sq == null || !sq.isSqVisible()) continue;
                    for (MyGridSquare.SubSquare sub : sq.getPoliNotes()) {
                        MyTrack t = this.mixer.getTrackFromId(sub.getTrack());
                        clipboard.add(new ClipNote(row - r1, col - c1, sub.getVelocity(),
                                sub.isVisible(), !sub.isAudible(), sub.isLinked(),
                                t != null && t.isDotted(), sub.getTrack(), sub.getChannel()));
                    }
                }
            }
        } else {
            int ch = this.mixer.getCurrentChannelOfCurrentTrack();
            int tr = this.mixer.getCurrentTrackId();
            for (int row = r1; row <= r2; row++) {
                for (int col = c1; col <= c2; col++) {
                    MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                    if (sq == null || !sq.isSqVisible()) continue;
                    for (MyGridSquare.SubSquare sub : sq.getPoliNotes()) {
                        if (sub.getChannel() == ch && sub.getTrack() == tr) {
                            clipboard.add(new ClipNote(row - r1, col - c1, sub.getVelocity(),
                                    sub.isVisible(), !sub.isAudible(), sub.isLinked(),
                                    this.mixer.getCurrentTrack().isDotted(), tr, ch));
                            break;
                        }
                    }
                }
            }
        }
        selectionActive = false;
    }

    /**
     * [CA] Tecla Supr sobre la selecció de la graella: esborra el que hi ha
     * (notes, i acords i lletres si toca) en un sol pas d'undo, igual que
     * Ctrl+X però <b>sense tocar el porta-retalls</b>. Reusa {@link #cutSelection()}
     * —que és qui sap què s'esborra— i en restaura el porta-retalls.
     * <p>
     * [EN] Delete key over the grid selection: erases what is there (notes, and
     * chords and lyrics when applicable) as one undo step, like Ctrl+X but
     * <b>leaving the clipboard alone</b>. Reuses {@link #cutSelection()} —which
     * knows what gets erased— and restores the clipboard afterwards.
     *
     * @return [CA] cert si hi havia selecció / [EN] true if there was a selection
     */
    public boolean deleteSelection() {
        if (!selectionActive) return false;
        var bkNotes = clipboard;
        var bkChords = clipboardChords;
        var bkLyrics = clipboardLyrics;
        boolean bkMulti = clipboardMultiTrack;
        cutSelection();
        clipboard = bkNotes;
        clipboardChords = bkChords;
        clipboardLyrics = bkLyrics;
        clipboardMultiTrack = bkMulti;
        return true;
    }

    /**
     * [CA] Tecla Supr sobre la selecció de la franja de lletra: esborra les
     * síl·labes marcades (un sol pas d'undo) sense tocar el porta-retalls.
     * <p>
     * [EN] Delete key over the lyrics-strip selection: erases the marked
     * syllables (one undo step) leaving the clipboard alone.
     *
     * @return [CA] cert si hi havia selecció / [EN] true if there was a selection
     */
    public boolean deleteLyricsSelection() {
        if (!myLyrics.isSelectionActive()) return false;
        var bk = lyricsClipboard;
        cutLyricsSelection();
        lyricsClipboard = bk;
        return true;
    }

    /** Copies selection to clipboard, then erases it (undoable). */
    public void cutSelection() {
        if (!selectionActive) return;
        int r1 = Math.min(selStartRow, selEndRow);
        int r2 = Math.max(selStartRow, selEndRow);
        int c1 = Math.min(selStartCol, selEndCol);
        int c2 = Math.max(selStartCol, selEndCol);
        copySelection(); // sets clipboardMultiTrack and fills clipboard; clears selectionActive
        // Una selecció només d'acords o de lletra (cap nota) també s'ha d'esborrar.
        if ((clipboard == null || clipboard.isEmpty())
                && clipboardChords.isEmpty() && clipboardLyrics.isEmpty()) return;
        mouseSequence = new MouseSequence(this);
        if (clipboardMultiTrack) {
            // Esborra notes de tots els tracks a la zona seleccionada
            for (int row = r1; row <= r2; row++) {
                for (int col = c1; col <= c2; col++) {
                    MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                    if (sq == null) continue;
                    for (MyGridSquare.SubSquare sub : new ArrayList<>(sq.getPoliNotes())) {
                        int savedTr = this.mixer.getCurrentTrackId();
                        int savedCh = this.mixer.getCurrentChannelOfCurrentTrack();
                        this.mixer.setCurrentTrack(sub.getTrack());
                        removeNoteAtCell(row, col);
                        this.mixer.setCurrentTrack(savedTr);
                    }
                }
            }
        } else {
            for (int row = r1; row <= r2; row++) {
                for (int col = c1; col <= c2; col++) {
                    removeNoteAtCell(row, col);
                }
            }
        }
        // Elimina accords de la selecció si n'hi ha al clipboard
        if (!clipboardChords.isEmpty()) {
            for (ClipChord cc : clipboardChords) {
                int col = c1 + cc.colOffset;
                Chord existing = allPurposeScore.getChordSimbolLine().get(col);
                if (existing != null) {
                    mouseSequence.addChordRemove(col, existing);
                    allPurposeScore.removeChordSymbol(col);
                }
            }
            redrawChordLine();
        }
        // Elimina lletres de la selecció si n'hi ha al clipboard
        if (!clipboardLyrics.isEmpty()) {
            for (ClipLyric cl : clipboardLyrics) {
                int col = c1 + cl.colOffset;
                String existing = myLyrics.getLyric(col, cl.trackId);
                if (existing != null) {
                    mouseSequence.addLyricRemove(col, cl.trackId, existing);
                    myLyrics.removeLyric(col, cl.trackId);
                }
            }
            myLyrics.drawFullLyricsInOffscreen();
        }
        if (!mouseSequence.isEmpty()) afegirEvent(mouseSequence);
        mouseSequence = null;
        this.needsSaving = true;
    }

    /** Replicate selection to the right. toEnd=false: one copy; toEnd=true: ask target measure. */
    public void replicateSelection(boolean toEnd) {
        if (!selectionActive) return;
        int r1 = Math.min(selStartRow, selEndRow);
        int r2 = Math.max(selStartRow, selEndRow);
        int c1 = Math.min(selStartCol, selEndCol);
        int c2 = Math.max(selStartCol, selEndCol);
        int selWidth = c2 - c1 + 1;
        long activeTracksR = mixer.getTracks().stream().filter(t -> !t.isDeleted()).count();
        boolean allTracks;
        if (activeTracksR > 1) {
            int res = MyDialogs.demanaConfirmacio(
                    I18n.t("copy.allTracks.confirm"), I18n.t("copy.allTracks.title"));
            allTracks = (res == javax.swing.JOptionPane.YES_OPTION);
        } else {
            allTracks = false;
        }
        mouseSequence = new MouseSequence(this);
        if (!toEnd) {
            pasteSelectionCopy(r1, r2, c1, c2, c2 + 1, c2 + selWidth, allTracks);
            selStartCol = c2 + 1;
            selEndCol   = c2 + selWidth;
        } else {
            // Calcula el darrer compàs actual
            int stopCol = allPurposeScore.getStopCol();
            int colsPerMeasure = Settings.getnColsBeat() * allPurposeScore.getNumBeatsMeasure();
            if (colsPerMeasure <= 0) colsPerMeasure = 1;
            int[] stopMB = allPurposeScore.getMeasureAndBeatAt(Math.max(0, stopCol - 1));
            int lastMeasure = stopMB[0];

            String input = MyDialogs.mostraInputDialog(
                    I18n.t("replicate.toMeasure.prompt"),
                    I18n.t("replicate.toMeasure.title"),
                    String.valueOf(lastMeasure));
            if (input == null) { mouseSequence = null; return; }
            int targetMeasure;
            try { targetMeasure = Integer.parseInt(input); }
            catch (NumberFormatException ex) { mouseSequence = null; return; }

            // Col final del compàs objectiu; intenta posició exacta via changeMap
            int targetEndCol;
            int fc = allPurposeScore.getFirstColOfMeasure(targetMeasure);
            if (fc >= 0) {
                targetEndCol = fc + colsPerMeasure - 1;
            } else {
                // Compàs més enllà del contingut actual — extrapola des de stopCol
                targetEndCol = stopCol + (targetMeasure - lastMeasure) * colsPerMeasure - 1;
            }
            if (targetEndCol < c2) { mouseSequence = null; return; }

            // Amplia el buffer i els offscreens si cal
            if (targetEndCol >= allPurposeScore.getNColsBuffer()) {
                int colsPerPage = allPurposeScore.getFixedColsPerPage();
                int newNCols = targetEndCol + 2 * colsPerPage;
                allPurposeScore.resizeOffscreen(newNCols);
                myChordSymbolLine.resizeOffscreen(newNCols);
                myLyrics.resizeOffscreen(newNCols);
            }

            int destStart = c2 + 1;
            while (destStart <= targetEndCol) {
                int destEnd = Math.min(destStart + selWidth - 1, targetEndCol);
                pasteSelectionCopy(r1, r2, c1, c2, destStart, destEnd, allTracks);
                destStart += selWidth;
            }
            selectionActive = false;
        }
        if (!mouseSequence.isEmpty()) afegirEvent(mouseSequence);
        mouseSequence = null;
        this.needsSaving = true;
        this.allPurposeScore.updateStopMarker();
        refreshAnacrusis();
        if (selectionActive) {
            int newSelStart = Math.min(selStartCol, selEndCol);
            if (newSelStart >= allPurposeScore.getCurrentCol()) {
                navigateToScoreCol(newSelStart);
            }
        }
        updateTextOfButtons();
    }

    /**
     * [CA] Assegura que la columna indicada quedi dins de la pàgina visible,
     * passant pàgina si cal (endavant o enrere). A diferència de
     * {@link #navigateToScoreCol(int)}, que porta la columna al playbar i
     * desplaça la vista contínuament, això conserva la paginació: només salta
     * quan la columna surt de la pàgina. Ho fa servir l'edició de la lletra per
     * seguir escrivint quan el cursor passa del final de la pàgina.
     * <p>
     * [EN] Ensures the given column is inside the visible page, turning pages
     * (forward or back) if needed. Unlike {@link #navigateToScoreCol(int)},
     * which brings the column to the playbar and scrolls continuously, this
     * keeps the pagination: it only jumps when the column falls outside the
     * page. Used by lyrics editing to keep typing past the end of a page.
     *
     * @param col [CA] columna de partitura que ha de ser visible / [EN] score column that must be visible
     * @return [CA] cert si s'ha canviat de pàgina / [EN] true if the page changed
     */
    public boolean ensureScoreColVisible(int col) {
        if (col < 0) return false;
        int nColsCam = Settings.getnColsCam();
        int startCol = allPurposeScore.getCurrentCol();
        int guard = 0;
        while (col >= allPurposeScore.getCurrentCol() && guard++ < 4096) {
            // El buffer només creix sota demanda; sense això nextPage() es
            // negaria a avançar més enllà del contingut ja escrit.
            expandBufferIfNeeded(allPurposeScore.getCurrentCol()
                    + allPurposeScore.getFixedColsPerPage());
            int before = allPurposeScore.getCurrentCol();
            cam.nextPage();
            if (allPurposeScore.getCurrentCol() == before) break; // no es pot avançar més
        }
        while (col < allPurposeScore.getCurrentCol() - nColsCam && guard++ < 4096) {
            int before = allPurposeScore.getCurrentCol();
            cam.prevPage();
            if (allPurposeScore.getCurrentCol() == before) break;
        }
        if (allPurposeScore.getCurrentCol() == startCol) return false;
        updateTextOfButtons();
        drawFull(true);
        return true;
    }

    /** Navega perquè targetScoreCol quedi al playBar. */
    private void navigateToScoreCol(int targetScoreCol) {
        int camPBar      = cam.getPlayBar();
        int firstParent  = allPurposeScore.getFirstParentCol();
        int nColsCam     = cam.getnCols();
        int delay        = allPurposeScore.getDelay(!allPurposeScore.isUseScreenKeyboardRight());
        int newCurrentCol = targetScoreCol - camPBar + firstParent + nColsCam - delay;
        newCurrentCol = Math.max(0, newCurrentCol);
        allPurposeScore.setCurrentCol(newCurrentCol);
    }

    private void pasteSelectionCopy(int r1, int r2, int srcC1, int srcC2, int destStart, int destEnd, boolean allTracks) {
        for (int row = r1; row <= r2; row++) {
            for (int col = srcC1; col <= srcC2; col++) {
                int destCol = destStart + (col - srcC1);
                if (destCol > destEnd) break;
                MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                if (sq == null) continue;
                if (allTracks) {
                    for (MyGridSquare.SubSquare sub : sq.getPoliNotes()) {
                        if (!sub.isVisible()) continue;
                        int savedTr = this.mixer.getCurrentTrackId();
                        this.mixer.setCurrentTrack(sub.getTrack());
                        addNoteAtCell(row, destCol);
                        if (sub.isLinked()) {
                            MyGridSquare dest = this.allPurposeScore.getGridSquare(row, destCol);
                            if (dest != null) linkNoteAtCell(dest);
                        }
                        this.mixer.setCurrentTrack(savedTr);
                    }
                } else {
                    int ch = this.mixer.getCurrentChannelOfCurrentTrack();
                    int tr = this.mixer.getCurrentTrackId();
                    MyGridSquare.SubSquare matchSub = sq.getPoliNotes().stream()
                            .filter(n -> n.getChannel() == ch && n.getTrack() == tr && n.isVisible())
                            .findFirst().orElse(null);
                    if (matchSub == null) continue;
                    addNoteAtCell(row, destCol);
                    if (matchSub.isLinked()) {
                        MyGridSquare dest = this.allPurposeScore.getGridSquare(row, destCol);
                        if (dest != null) linkNoteAtCell(dest);
                    }
                }
            }
        }
    }

    /**
     * [CA] Camí <b>antic</b> d'enganxar: tria el track de destí i arma el mode
     * PASTE, que col·loca al clic següent amb un fantasma de previsualització.
     * Es manté per a qui ja hi estigui acostumat, però <b>no es documenta</b>
     * enlloc: ni a l'ajuda ni als tips. El camí que s'explica és marcar el punt
     * abans amb Ctrl+clic i enganxar-hi amb Ctrl+V ({@link #pasteAtSelection()}).
     * <p>
     * Hi arriba {@link #pasteWithoutPoint()}, o sigui només quan es prem Ctrl+V
     * sense cap punt marcat.
     * <p>
     * [EN] <b>Old</b> paste path: picks the target track and arms PASTE mode,
     * which places on the next click with a preview ghost. Kept for whoever is
     * used to it, but <b>documented nowhere</b>: not in the help, not in the
     * tips. The path that is explained is marking the point first with
     * Ctrl+click and pasting with Ctrl+V ({@link #pasteAtSelection()}).
     */
    public void startPaste() {
        if (clipboard == null || clipboard.isEmpty()) return;
        selectionActive = false;
        pendingPaste = true;
        if (clipboardMultiTrack) {
            // Multi-track: cada nota va al seu track original; no cal triar destí
            this.pasteTr     = -1;
            this.pasteCh     = -1;
            this.pasteDotted = false;
        } else {
            int targetTr = showTrackPickerDialog();
            if (targetTr == -1) {
                pendingPaste = false;
                return;
            }
            this.pasteTr     = targetTr;
            this.pasteCh     = this.mixer.getCurrentChannelOfTrack(targetTr);
            this.pasteDotted = this.mixer.getTrackFromId(targetTr).isDotted();
        }
        showPasteTip();
    }

    /**
     * [CA] Ctrl+V amb un punt d'enganxada ja marcat: enganxa de dret, sense
     * demanar cap clic. El punt és la <b>selecció</b> de la graella, que un
     * Ctrl+clic deixa d'una sola cel·la —el mateix gest que fa una selecció
     * gran arrossegant—, i l'àncora és el seu angle superior esquerre.
     * <p>
     * [CA] Si no n'hi ha cap de marcat torna <b>fals</b> i qui crida cau al
     * mecanisme antic ({@link #startPaste()}): Ctrl+V, missatge, i un clic per
     * col·locar. Es manté viu però no es documenta enlloc; el camí que
     * s'explica a l'ajuda i als tips és aquest.
     * <p>
     * [EN] Ctrl+V with a paste point already marked: pastes straight away,
     * asking for no click. The point is the grid <b>selection</b>, which a
     * Ctrl+click leaves one cell wide —the same gesture that makes a large
     * selection by dragging—, and the anchor is its top-left corner.
     * <p>
     * [EN] With none marked it returns <b>false</b> and the caller falls back
     * to the old mechanism ({@link #startPaste()}): Ctrl+V, a message, and a
     * click to place. It stays alive but is documented nowhere; the path the
     * help and the tips explain is this one.
     *
     * @return [CA] cert si ha enganxat / [EN] true when it pasted
     */
    public boolean pasteAtSelection() {
        if (clipboard == null || clipboard.isEmpty()) return false;
        if (!selectionActive) return false;
        int anchorRow = Math.min(selStartRow, selEndRow);
        int anchorCol = Math.min(selStartCol, selEndCol);
        if (clipboardMultiTrack) {
            // Multipista: cada nota va al seu track original, no cal triar destí
            this.pasteTr     = -1;
            this.pasteCh     = -1;
            this.pasteDotted = false;
        } else {
            int targetTr = showTrackPickerDialog();
            if (targetTr == -1) return true;   // cancel·lat, però la tecla ja és nostra
            this.pasteTr     = targetTr;
            this.pasteCh     = this.mixer.getCurrentChannelOfTrack(targetTr);
            this.pasteDotted = this.mixer.getTrackFromId(targetTr).isDotted();
        }
        selectionActive = false;
        finalizeHardPaste(anchorRow, anchorCol);
        refreshAnacrusis();
        return true;
    }

    /**
     * [CA] Ctrl+V sense cap punt marcat. Amb notes al porta-retalls engega el
     * mecanisme antic; amb lletra, demana el Ctrl+clic, que és l'únic camí que
     * hi ha. Separar-ho d'{@link #pasteAtSelection()} manté la regla simple:
     * qui decideix quin porta-retalls mana és <b>on hi ha la selecció</b>.
     * <p>
     * [EN] Ctrl+V with no point marked. With notes in the clipboard it starts
     * the old mechanism; with lyrics, it asks for the Ctrl+click, which is the
     * only way there. Keeping it apart from {@link #pasteAtSelection()} keeps
     * the rule simple: what decides which clipboard wins is <b>where the
     * selection is</b>.
     */
    public void pasteWithoutPoint() {
        if (clipboard != null && !clipboard.isEmpty()) {
            startPaste();
            return;
        }
        if (!lyricsClipboard.isEmpty()) {
            showCenteredTip(I18n.t("paste.lyrics.point.tip"));
        }
    }

    public boolean isPendingPaste() { return pendingPaste; }

    public void cancelPaste() {
        if (pasteCurrentRow >= 0) removePasteGhost(pasteCurrentRow, pasteCurrentCol);
        pendingPaste = false;
        dragMode = DragMode.NONE;
        pasteCurrentRow = -1;
        pasteCurrentCol = -1;
    }

    /** Simple track picker using JOptionPane. Returns the chosen track ID, or -1 if cancelled. */
    private int showTrackPickerDialog() {
        int curId = this.mixer.getCurrentTrackId();
        // Skip dialog if current track is drums
        if (curId == this.mixer.getDrumsTrackId()) return curId;

        List<String> nameList = new ArrayList<>();
        List<Integer> idList  = new ArrayList<>();
        List<MyTrack> tracks = this.mixer.getTracks();
        for (int i = 0; i < tracks.size(); i++) {
            nameList.add(tracks.get(i).getName());
            idList.add(i);
        }
        MyTrack chordTrack = this.mixer.getChordTrack();
        if (chordTrack != null && this.allPurposeScore.hasAnyChords()) {
            nameList.add(chordTrack.getName());
            idList.add(this.mixer.getChordTrackId());
        }
        MyTrack drumsTrack = this.mixer.getDrumsTrack();
        if (drumsTrack != null && drumsTrack.getnNotes() > 0) {
            nameList.add(drumsTrack.getName());
            idList.add(this.mixer.getDrumsTrackId());
        }
        // Skip dialog if only one track
        if (nameList.size() <= 1) return curId;

        String[] names = nameList.toArray(new String[0]);
        int defaultIdx = idList.indexOf(curId);
        if (defaultIdx < 0) defaultIdx = 0;
        Object picked = JOptionPane.showInputDialog(
                this.ui,
                I18n.t("paste.trackPicker.message"),
                I18n.t("paste.trackPicker.title"),
                JOptionPane.PLAIN_MESSAGE,
                null,
                names,
                names[defaultIdx]);
        if (picked == null) return -1;
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(picked)) return idList.get(i);
        }
        return curId;
    }

    /** Place the paste ghost (temp) into the grid without track-count or undo recording. */
    private void placePasteGhost(int anchorRow, int anchorCol) {
        if (clipboard == null) return;
        int nKeys = this.allPurposeScore.getnKeys();
        int nCols = this.allPurposeScore.getNumCols();
        for (ClipNote n : clipboard) {
            int row = anchorRow + n.rowOffset;
            int col = anchorCol + n.colOffset;
            if (row < 0 || row >= nKeys || col < 0 || col >= nCols) continue;
            int ch = clipboardMultiTrack ? n.channel : pasteCh;
            int tr = clipboardMultiTrack ? n.trackId : pasteTr;
            MyGridSquare sq = this.allPurposeScore.addNoteToSquare(
                    row, col, 1, Settings.getnRowsSquare(),
                    (MyComponent) allPurposeScore, this, allPurposeScore, this.getCam(),
                    ch, tr, n.velocity, n.visible, n.muted, n.linked, n.dotted);
            sq.updateState();
        }
    }

    /** Remove the paste ghost from the grid. */
    private void removePasteGhost(int anchorRow, int anchorCol) {
        if (clipboard == null) return;
        int nKeys = this.allPurposeScore.getnKeys();
        int nCols = this.allPurposeScore.getNumCols();
        for (int i = clipboard.size() - 1; i >= 0; i--) {
            ClipNote n = clipboard.get(i);
            int row = anchorRow + n.rowOffset;
            int col = anchorCol + n.colOffset;
            if (row < 0 || row >= nKeys || col < 0 || col >= nCols) continue;
            int ch = clipboardMultiTrack ? n.channel : pasteCh;
            int tr = clipboardMultiTrack ? n.trackId : pasteTr;
            this.allPurposeScore.removeNoteFromSquare(row, col, ch, tr);
            MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
            if (sq != null) sq.updateState();
        }
    }

    /** Actually place notes at final anchor, track counts included, and create PasteEvent. */
    private void finalizeHardPaste(int anchorRow, int anchorCol) {
        if (clipboard == null || clipboard.isEmpty()) return;
        int nKeys = this.allPurposeScore.getnKeys();
        int nCols = this.allPurposeScore.getNumCols();
        // El fragment pot arribar més enllà del buffer i de la vista actual.
        // Aquest camí escriu amb addNoteToSquare, que (a diferència
        // d'addNoteAtCell) no amplia el buffer: les notes hi eren al model i
        // sonaven, però no hi havia offscreen on dibuixar-les.
        int pasteLastCol = anchorCol;
        for (ClipNote n : clipboard) {
            pasteLastCol = Math.max(pasteLastCol, anchorCol + n.colOffset);
        }
        expandBufferIfNeeded(pasteLastCol);
        List<ClipNote> placed = new ArrayList<>();
        // Cel·les del porta-retalls (fila, columna, pista): una cel·la «enllaçada» només és una continuació
        // si la del davant també és al fragment. Si el fragment comença a mig d'una nota (la primera cel·la
        // copiada és la cua d'una nota que queda fora), enganxada just darrere d'una altra nota
        // s'hi enganxava formant una sola nota: ha de ser una nota nova (el cap).
        java.util.Set<String> clipCells = new java.util.HashSet<>();
        for (ClipNote n : clipboard) {
            int tr0 = clipboardMultiTrack ? n.trackId : pasteTr;
            clipCells.add(n.rowOffset + "," + n.colOffset + "," + tr0);
        }
        for (ClipNote n : clipboard) {
            int row = anchorRow + n.rowOffset;
            int col = anchorCol + n.colOffset;
            if (row < 0 || row >= nKeys || col < 0 || col >= nCols) continue;
            int ch = clipboardMultiTrack ? n.channel : pasteCh;
            int tr = clipboardMultiTrack ? n.trackId : pasteTr;
            MyTrack track = this.mixer.getTrackFromId(tr);
            if (track == null) continue;
            track.oneNoteMore();
            boolean linkedOk = n.linked && clipCells.contains(n.rowOffset + "," + (n.colOffset - 1) + "," + tr);
            MyGridSquare sq = this.allPurposeScore.addNoteToSquare(
                    row, col, 1, Settings.getnRowsSquare(),
                    (MyComponent) allPurposeScore, this, allPurposeScore, this.getCam(),
                    ch, tr, n.velocity, n.visible, n.muted, linkedOk, n.dotted);
            // I al revés: si la cel·la següent (fora del fragment) és una continuació «òrfena», passa a ser
            // el cap d'una nota, o s'enganxaria a la cua del que s'acaba d'enganxar.
            if (!clipCells.contains(n.rowOffset + "," + (n.colOffset + 1) + "," + tr) && col + 1 < nCols) {
                MyGridSquare nxt = this.allPurposeScore.getGridSquare(row, col + 1);
                if (nxt != null && nxt.isSq_is_linked()) {
                    final int fTr = tr;
                    boolean hasTrackNote = nxt.getPoliNotes().stream()
                            .anyMatch(x -> x.getTrack() == fTr && x.isVisible());
                    if (hasTrackNote) nxt.unlinkNote(ch, tr, n.velocity, n.visible, n.muted, true, n.dotted);
                }
            }
            sq.updateState();
            if (col + 1 > this.allPurposeScore.getLastColWritten())
                this.allPurposeScore.setLastColWritten(col + 1);
            // Es guarda la còpia amb l'enllaç ja corregit: el refer (redo) del PasteEvent la fa servir.
            placed.add(linkedOk == n.linked ? n : new ClipNote(n.rowOffset, n.colOffset, n.velocity,
                    n.visible, n.muted, linkedOk, n.dotted, n.trackId, n.channel));
        }
        // Redibuixa tot l'interval enganxat, no només la càmera: el fragment pot
        // abastar pàgines que ara mateix no es veuen.
        this.allPurposeScore.drawColRangeInOffscreen(anchorCol, pasteLastCol);
        // Enganxa accords (si n'hi ha al clipboard) i registra-ho per a undo
        Map<Integer, Chord> newChordsMap = new java.util.LinkedHashMap<>();
        Map<Integer, Chord> oldChordsMap = new java.util.LinkedHashMap<>();
        if (!clipboardChords.isEmpty()) {
            for (ClipChord cc : clipboardChords) {
                int col = anchorCol + cc.colOffset;
                if (col < 0 || col >= this.allPurposeScore.getNumCols()) continue;
                oldChordsMap.put(col, allPurposeScore.getChordSimbolLine().get(col));
                allPurposeScore.placeChordSymbol(cc.chord, col);
                newChordsMap.put(col, cc.chord);
            }
            redrawChordLine();
        }
        // Enganxa lletres (si n'hi ha al clipboard) i registra-ho per a undo
        List<ClipLyric> newLyricsList = new ArrayList<>();
        List<ClipLyric> oldLyricsList = new ArrayList<>();
        boolean pasteLyrics = !clipboardLyrics.isEmpty()
                && MyDialogs.demanaConfirmacio(
                        I18n.t("paste.lyrics.confirm"),
                        I18n.t("paste.lyrics.title")) == javax.swing.JOptionPane.YES_OPTION;
        if (pasteLyrics) {
            for (ClipLyric cl : clipboardLyrics) {
                int col = anchorCol + cl.colOffset;
                if (col < 0 || col >= this.allPurposeScore.getNumCols()) continue;
                String oldText = myLyrics.getLyric(col, cl.trackId);
                if (oldText != null) {
                    oldLyricsList.add(new ClipLyric(col - anchorCol, cl.trackId, oldText));
                }
                myLyrics.setLyric(col, cl.trackId, cl.text);
                newLyricsList.add(new ClipLyric(col - anchorCol, cl.trackId, cl.text));
            }
            myLyrics.drawFullLyricsInOffscreen();
        }
        if (!placed.isEmpty() || !newChordsMap.isEmpty() || !newLyricsList.isEmpty()) {
            afegirEvent(new PasteEvent(this, placed, anchorRow, anchorCol,
                    pasteCh, pasteTr, clipboardMultiTrack, newChordsMap, oldChordsMap,
                    newLyricsList, oldLyricsList));
        }
        this.needsSaving = true;
    }

    // ── END Copy / Cut / Paste ───────────────────────────────────────────────────

    /** Afegeix una nota al cell (row,col) del track actual i la registra al mouseSequence. */
    private void addNoteAtCell(int row, int col) {
        expandBufferIfNeeded(col);
        MyTrack tr = this.mixer.getCurrentTrack();
        tr.oneNoteMore();
        MyGridSquare sq = this.allPurposeScore.addNoteToSquare(row, col, 1, Settings.getnRowsSquare(),
                (MyComponent) allPurposeScore, this, allPurposeScore, this.getCam(),
                this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId(),
                this.mixer.getCurrentTrack().getVelocity(), true, false, false,
                this.mixer.getCurrentTrack().isDotted());
        lastNote = this.allPurposeScore.getGridSquare(row, col);
        mouseSequence.addChange(sq, true,
                this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId(),
                this.mixer.getCurrentTrack().getVelocity(),
                sq.isSqVisible(), !sq.isSqAudible(), sq.isSq_is_linked(),
                this.mixer.getCurrentTrack().isDotted());
        if (col + 1 > this.allPurposeScore.getLastColWritten())
            this.allPurposeScore.setLastColWritten(col + 1);
    }

    /** Elimina la nota al cell (row,col) del track actual i la registra al mouseSequence. */
    private void removeNoteAtCell(int row, int col) {
        MyGridSquare square = this.allPurposeScore.getGridSquare(row, col);
        if (square == null || !square.isSqVisible()) return;
        MyGridSquare nextSq = square.next();
        MyGridSquare.SubSquare note = this.allPurposeScore.removeNoteFromSquare(row, col,
                this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId());
        if (note == null) return;
        mouseSequence.addChange(square, false,
                this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId(),
                note.getVelocity(), note.isVisible(), !note.isAudible(), note.isLinked(),
                this.mixer.getCurrentTrack().isDotted());
        if (nextSq != null && nextSq.isSqVisible() && isCurrentTrackNoteLinked(nextSq)) {
            nextSq.unlinkNote(this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId(),
                    SoundWithMidi.getCurrentKeyboardVelocity(), false, false, false,
                    this.mixer.getCurrentTrack().isDotted());
            mouseSequence.addLinkChange(nextSq,
                    this.mixer.getCurrentChannelOfCurrentTrack(), this.mixer.getCurrentTrackId(),
                    SoundWithMidi.getCurrentKeyboardVelocity(), true, false,
                    this.mixer.getCurrentTrack().isDotted(), true, false);
        }
        removeOrphanLyric(col, this.mixer.getCurrentTrackId(), mouseSequence);
    }

    /**
     * [CA] La lletra penja del cap de la nota: si en esborrar una nota la pista
     * es queda sense cap de nota en aquella columna, se n'esborra la síl·laba.
     * Es registra a la seqüència (si n'hi ha) perquè l'undo la recuperi.
     * <p>
     * [EN] A lyric hangs from the note head: when deleting a note leaves the
     * track with no note head at that column, its syllable is deleted too. It
     * is recorded in the sequence (if any) so undo brings it back.
     *
     * @param col [CA] columna de la nota esborrada / [EN] column of the deleted note
     * @param tr  [CA] id de la pista / [EN] track id
     * @param seq [CA] seqüència d'undo, o {@code null} / [EN] undo sequence, or {@code null}
     */
    private void removeOrphanLyric(int col, int tr, MouseSequence seq) {
        if (myLyrics.hasNoteHeadAt(col, tr)) return;
        for (int v = 1; v <= myLyrics.nombreEstrofes(tr); v++) {
            int clau = MyLyrics.clau(tr, v);
            String text = myLyrics.getLyric(col, clau);
            if (text == null) continue;
            if (seq != null) seq.addLyricRemove(col, clau, text);
            myLyrics.removeLyric(col, clau);
        }
        myLyrics.drawFullLyricsInOffscreen();
    }

    /**
     * [CA] Cert si el track actual ja té una nota visible a la cel·la indicada.
     * <p>
     * [EN] True if the current track already has a visible note in the given cell.
     *
     * @param row [CA] fila / [EN] row
     * @param col [CA] columna / [EN] column
     * @return [CA] cert si ja hi ha nota del track actual / [EN] true if the current track already has a note there
     */
    private boolean currentTrackHasNoteAt(int row, int col) {
        MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
        if (sq == null) return false;
        final int ch = this.mixer.getCurrentChannelOfCurrentTrack();
        final int tr = this.mixer.getCurrentTrackId();
        return sq.getPoliNotes().stream()
                .anyMatch(n -> n.getChannel() == ch && n.getTrack() == tr && n.isVisible());
    }

    /**
     * [CA] Cert si la nota del track ACTUAL en aquest square és una continuació.
     * No es pot fer servir {@code sq.isSq_is_linked()}: aquell flag és un AND
     * sobre tots els tracks visibles i, a més, és un valor calculat a
     * {@code updateState()}, o sigui que durant un drag (que processa diverses
     * cel·les sense repintar entremig) pot estar caducat.
     * <p>
     * [EN] True if the CURRENT track's note in this square is a continuation.
     * {@code sq.isSq_is_linked()} cannot be used: that flag is an AND over all
     * visible tracks and is cached in {@code updateState()}, so during a drag
     * (which processes several cells with no repaint in between) it can be stale.
     *
     * @param sq [CA] cel·la a comprovar / [EN] cell to check
     * @return [CA] cert si la nota del track actual està enllaçada / [EN] true if the current track's note is linked
     */
    private boolean isCurrentTrackNoteLinked(MyGridSquare sq) {
        if (sq == null) return false;
        final int ch = this.mixer.getCurrentChannelOfCurrentTrack();
        final int tr = this.mixer.getCurrentTrackId();
        return sq.getPoliNotes().stream()
                .anyMatch(n -> n.getChannel() == ch && n.getTrack() == tr
                        && n.isVisible() && n.isLinked());
    }

    /** Linka la nota d'un square i registra el canvi al mouseSequence per undo. */
    private void linkNoteAtCell(MyGridSquare sq) {
        int ch = this.mixer.getCurrentChannelOfCurrentTrack();
        int tr = this.mixer.getCurrentTrackId();
        if (tremoloActive) {
            // Durant el tremolo no linkem físicament (les notes es mostren com a separades),
            // però marquem la square com a continuació perquè es re-linki en desactivar.
            final int fCh = ch, fTr = tr;
            sq.getPoliNotes().stream()
                .filter(n -> n.getChannel() == fCh && n.getTrack() == fTr)
                .findFirst()
                .ifPresent(n -> n.setFirstSquareOfNote(false));
            return;
        }
        int vel = SoundWithMidi.getCurrentKeyboardVelocity();
        boolean wasMuted = !sq.isSqAudible();
        boolean wasDotted = this.mixer.getCurrentTrack().isDotted();
        sq.linkNote(ch, tr, vel, true, wasMuted, false, wasDotted);
        mouseSequence.addLinkChange(sq, ch, tr, vel, true, wasMuted, wasDotted, false, true);
    }

    /** Deslinka la nota d'un square i registra el canvi al mouseSequence per undo. */
    private void unlinkNoteForUndo(MyGridSquare sq) {
        int ch = this.mixer.getCurrentChannelOfCurrentTrack();
        int tr = this.mixer.getCurrentTrackId();
        int vel = SoundWithMidi.getCurrentKeyboardVelocity();
        boolean wasMuted = !sq.isSqAudible();
        boolean wasDotted = this.mixer.getCurrentTrack().isDotted();
        boolean wasLinked = isCurrentTrackNoteLinked(sq);
        sq.unlinkNote(ch, tr, vel, true, wasMuted, false, wasDotted);
        if (wasLinked) {
            mouseSequence.addLinkChange(sq, ch, tr, vel, true, wasMuted, wasDotted, true, false);
        }
    }

    /** Processa un cell individual durant el drag, segons el dragMode actiu. */
    private void processDragCell(int row, int col) {
        switch (dragMode) {
            case ADD: {
                MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                int curCh = this.mixer.getCurrentChannelOfCurrentTrack();
                int curTr = this.mixer.getCurrentTrackId();
                boolean currentTrackHasNote = sq != null && sq.getPoliNotes().stream()
                    .anyMatch(n -> n.getChannel() == curCh && n.getTrack() == curTr && n.isVisible());
                if (currentTrackHasNote) {
                    if (!isCurrentTrackNoteLinked(sq)) linkNoteAtCell(sq);
                } else {
                    addNoteAtCell(row, col);
                    MyGridSquare added = this.allPurposeScore.getGridSquare(row, col);
                    if (added != null) linkNoteAtCell(added);
                    this.keyboard.play(row);
                }
                break;
            }
            case ERASE:
                removeNoteAtCell(row, col);
                break;
            case EXTEND_PENDING: {
                int curCh2 = this.mixer.getCurrentChannelOfCurrentTrack();
                int curTr2 = this.mixer.getCurrentTrackId();
                if (col > extendStartCol) {
                    dragMode = DragMode.EXTEND_RIGHT;
                    // Link start note to its left neighbour if one exists (join notes).
                    if (extendStartCol > 0) {
                        MyGridSquare startSq = this.allPurposeScore.getGridSquare(extendStartRow, extendStartCol);
                        MyGridSquare leftSq = this.allPurposeScore.getGridSquare(extendStartRow, extendStartCol - 1);
                        if (startSq != null && startSq.isSqVisible() && !isCurrentTrackNoteLinked(startSq)
                                && leftSq != null && leftSq.isSqVisible()) {
                            linkNoteAtCell(startSq);
                        }
                    }
                    MyGridSquare nextSq = this.allPurposeScore.getGridSquare(row, col);
                    boolean nextHasNote = nextSq != null && nextSq.getPoliNotes().stream()
                        .anyMatch(n -> n.getChannel() == curCh2 && n.getTrack() == curTr2 && n.isVisible());
                    if (nextHasNote) {
                        if (!isCurrentTrackNoteLinked(nextSq)) linkNoteAtCell(nextSq);
                        lastNote = nextSq;
                    } else {
                        addNoteAtCell(row, col);
                        MyGridSquare added = this.allPurposeScore.getGridSquare(row, col);
                        if (added != null) linkNoteAtCell(added);
                    }
                } else if (col < extendStartCol) {
                    dragMode = DragMode.EXTEND_LEFT;
                    MyGridSquare startSq = this.allPurposeScore.getGridSquare(extendStartRow, extendStartCol);
                    if (startSq != null && startSq.isSqVisible() && !isCurrentTrackNoteLinked(startSq))
                        linkNoteAtCell(startSq);
                    MyGridSquare nextSq = this.allPurposeScore.getGridSquare(row, col);
                    boolean nextHasNote = nextSq != null && nextSq.getPoliNotes().stream()
                        .anyMatch(n -> n.getChannel() == curCh2 && n.getTrack() == curTr2 && n.isVisible());
                    if (nextHasNote) {
                        boolean wasLinked = isCurrentTrackNoteLinked(nextSq);
                        if (!wasLinked) linkNoteAtCell(nextSq);  // linka durant el drag; el cap es determina al release
                        firstNote = nextSq;
                        firstNoteWasLinkedBeforeDrag = wasLinked;
                    } else {
                        addNoteAtCell(row, col);  // crea unlinked ✓
                        firstNote = this.allPurposeScore.getGridSquare(row, col);
                        firstNoteWasLinkedBeforeDrag = false;
                    }
                }
                break;
            }
            case EXTEND_RIGHT: {
                int curCh2 = this.mixer.getCurrentChannelOfCurrentTrack();
                int curTr2 = this.mixer.getCurrentTrackId();
                MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                boolean currentTrackHasNote = sq != null && sq.getPoliNotes().stream()
                    .anyMatch(n -> n.getChannel() == curCh2 && n.getTrack() == curTr2 && n.isVisible());
                if (currentTrackHasNote) {
                    if (!isCurrentTrackNoteLinked(sq)) linkNoteAtCell(sq);
                    lastNote = sq;
                } else {
                    addNoteAtCell(row, col);
                    MyGridSquare added = this.allPurposeScore.getGridSquare(row, col);
                    if (added != null) linkNoteAtCell(added);
                }
                break;
            }
            case EXTEND_LEFT: {
                int curCh2 = this.mixer.getCurrentChannelOfCurrentTrack();
                int curTr2 = this.mixer.getCurrentTrackId();
                MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                boolean currentTrackHasNote = sq != null && sq.getPoliNotes().stream()
                    .anyMatch(n -> n.getChannel() == curCh2 && n.getTrack() == curTr2 && n.isVisible());
                boolean isNewLeftmost = (firstNote == null || col < firstNote.getScoreCol());
                if (isNewLeftmost) {
                    // L'anterior firstNote passa a ser continuació (linked)
                    if (firstNote != null && !isCurrentTrackNoteLinked(firstNote)) linkNoteAtCell(firstNote);
                    if (currentTrackHasNote) {
                        boolean wasLinked = isCurrentTrackNoteLinked(sq);
                        if (!wasLinked) linkNoteAtCell(sq);  // linka durant el drag; el cap es determina al release
                        firstNote = sq;
                        firstNoteWasLinkedBeforeDrag = wasLinked;
                    } else {
                        addNoteAtCell(row, col);  // crea unlinked ✓
                        firstNote = this.allPurposeScore.getGridSquare(row, col);
                        firstNoteWasLinkedBeforeDrag = false;
                    }
                } else {
                    // No és el nou leftmost → linked
                    if (currentTrackHasNote) {
                        if (!isCurrentTrackNoteLinked(sq)) linkNoteAtCell(sq);
                    } else {
                        addNoteAtCell(row, col);
                        MyGridSquare added = this.allPurposeScore.getGridSquare(row, col);
                        if (added != null) linkNoteAtCell(added);
                    }
                }
                break;
            }
            default:
                break;
        }
    }

    /**
     * On mouse pressed, checks if a XiloKey or a MyGridSquare or a MyButton has
     * been pressed and activates it.
     *
     * @param posX [CA] coordenada X del ratolí / [EN] mouse X coordinate
     * @param posY [CA] coordenada Y del ratolí / [EN] mouse Y coordinate
     * @param shiftDown true if the Shift key is held (erase mode)
     * @param ctrlDown [CA] cert amb Ctrl premut (selecció, moure, replicar) / [EN] true with Ctrl held (select, move, replicate)
     * @param altDown [CA] cert amb Alt premut / [EN] true with Alt held
     */
    public void onMousePressed(double posX, double posY, boolean shiftDown, boolean ctrlDown, boolean altDown) {
        clipboardTipVisible = false;
        this.buttons.hideTip();
        lastTipButton = -1;
        lastTipKeyRow = -1;
        lastTipMarkKind = null;
        /* Exit lyrics edit mode on any click (commits pending text) */
        if (this.myLyrics.isEditMode()) {
            this.myLyrics.exitEditMode();
            this.needsSaving = true;
        }

        /* Check MyButton PRIMER — els botons han de funcionar sempre, fins i tot
           quan hi ha un canvi pendent. A més, els clics sobre botons no han
           d'esborrar la selecció activa (l'usuari pot navegar sense perdre-la). */
        int button = this.buttons.whichButton(posX, posY);
        if (button != -1) {
            this.buttons.onButtonPressed(button);
            this.lastButtonPressed = button;
            this.buttons.setModified(true);
            return;
        }

        /* Qualsevol clic sense Ctrl FORA DELS BOTONS deselecciona la selecció activa.
           Guardem si érem en selecció per consumir el clic a la graella
           sense afegir nota. */
        if (!ctrlDown) this.myLyrics.clearSelection();
        boolean wasDeselecting = !ctrlDown && selectionActive;
        if (wasDeselecting) {
            selectionActive = false;
            // Redibui immediatament perquè el sombrejat desaparegui abans
            // que qualsevol diàleg (acords, lyrics) s'obri per sobre
            this.allPurposeScore.drawCurrentCamInOffscreen();
            MyNewPanel panel = this.ui.getPanel();
            panel.paintImmediately(0, 0, panel.getWidth(), panel.getHeight());
        }

        /* Col·locar canvi pendent: qualsevol clic a la zona de la càmera col·loca
           el canvi. La columna es calcula des de posX (sense dependre de whichRow),
           de manera que clics al chord symbol line o al score funcionen igual. */
        if (pendingChange != null) {
            int col = this.allPurposeScore.getCol(posX);
            if (col >= 0) {
                pendingExact = ctrlDown;
                placePendingChangeAt(col);
                pendingExact = false;
            }
            return; // el clic queda consumit pel canvi pendent
        }

        /* Operació de columna pendent (insert/delete): el clic tria la columna. */
        if (pendingColumnOp != null) {
            int col = this.allPurposeScore.getCol(posX);
            if (col >= 0) executePendingColumnOpAt(col);
            return;
        }

        /* Check chord format button (left keyboard-column area of the chord strip) */
        if (isChordFormatButtonClick(posX, posY)) {
            myChordSymbolLine.cycleDisplayFormat();
            myChordSymbolLine.drawFullChordLineInOffscreen();
            drawFull(true);
            return;
        }

        /* Caixa de la lletra: la finestra de voltes i estrofes */
        if (isLyricsBox(posX, posY)) {
            SwingUtilities.invokeLater(() -> RepeatMenu.lletra(this));
            return;
        }

        /* Marca de canvi (tempo/to/volum) de la franja d'acords: el clic la
           selecciona i queda consumit, de manera que no s'obre el diàleg
           d'acords. Qualsevol altre clic fora d'un botó la deselecciona. */
        // La franja de marques no admet acords: un clic en un lloc buit s'ignora (no
        // obre el diàleg d'acords). Un clic sobre una marca la selecciona (a sota).
        if (isMarksLaneArea(posX, posY) && this.myChordSymbolLine.whichMark(posX, posY) == null) {
            this.clearMarkSelection();
            return;
        }
        MyChordSymbolLine.MarkBox mark = this.myChordSymbolLine.whichMark(posX, posY);
        if (mark != null) {
            this.selectedMarkCol  = mark.col;
            this.selectedMarkKind = mark.kind;
            this.selectedMarkToken = mark.token;
            this.redrawChordLine();
            return;
        }
        this.clearMarkSelection();

        /* Check chord symbol */
        int chordCol = this.myChordSymbolLine.whichCol(posX, posY);
        // if (Settings.IS_BU) chordCol = -1;
        if (chordCol != -1) {
            Chord oldchord = this.allPurposeScore.getChordSymbol(chordCol);
            Chord chord = this.myChordSymbolLine.enterChord(oldchord);

            if (chord != null && chord != oldchord) { // chord != oldchord means not cancelled
                if (chord.isValidChord()) {
                    this.allPurposeScore.placeChordSymbol(chord, chordCol);
                    afegirEvent(new ChordEvent(this, chordCol, oldchord, chord));
                    this.needsSaving = true;
                    this.myChordSymbolLine.setNeedsDrawing(true);
                    this.myChordSymbolLine.drawFullChordLineInOffscreen();
                }
            } else if (chord == null && oldchord != null) { // empty input = delete
                this.allPurposeScore.removeChordSymbol(chordCol);
                afegirEvent(new ChordEvent(this, chordCol, oldchord, null));
                this.needsSaving = true;
                this.myChordSymbolLine.setNeedsDrawing(true);
                this.myChordSymbolLine.drawFullChordLineInOffscreen();
            }
            this.drawFull(true);
            return;
        }

        /* Check lyrics strip: Ctrl selecciona, un clic normal entra a editar */
        int lyricsCol = this.myLyrics.whichCol(posX, posY);
        if (lyricsCol != -1) {
            if (ctrlDown) {
                // Ctrl+arrossegar marca un rang de paraules. La pista és la que
                // s'està veient, no la del mesclador: es selecciona el que es veu.
                if (this.myLyrics.isEditMode()) this.myLyrics.exitEditMode();
                this.myLyrics.setSelection(this.myLyrics.getDisplayKey(), lyricsCol, lyricsCol);
                dragMode = DragMode.LYRICS_SELECT;
                this.myLyrics.setNeedsDrawing(true);
                this.myLyrics.drawFullLyricsInOffscreen();
                this.drawFull(true);
                return;
            }
            if (this.allPurposeScore.getLastColWritten() == 0) {
                MyDialogs.mostraMissatge(I18n.t("myLyrics.noNotes.warning"), I18n.t("myLyrics.label"));
                return;
            }
            int trackId = this.getMixer().getCurrentTrackId();
            this.myLyrics.startEdit(lyricsCol, trackId, posX);
            this.drawFull(true);
            return;
        }

        /* Check XiloKey. */
        int keyId = this.keyboard.whichKey(posX, posY);
        if (keyId != -1) {
            if (this.getAllPurposeScore().getChoice().isSelecting()){
                this.buttons.hideTip();
                this.getAllPurposeScore().getChoice().selectChoice(keyId);
                deactivateSelectingMode();
                this.allPurposeScore.drawCurrentCamInOffscreen();
                this.getUi().getPanel().repinta(true);
                return;
            }
            this.keyboard.getKey(keyId).doNotHighlight(false);
            this.keyboard.play(keyId);
            this.lastXiloKeyPressed = keyId;
//            this.keyboard.thisAndAncestorsNeedDrawing();
            this.drawFull(true);
            return;
        }

        /* Check MyGridSquare. */
        int row = this.allPurposeScore.whichRow(posX, posY);
        if (row != -1) {
            if (wasDeselecting) return;  // clic consumit per deseleccionar; no afegir nota

            int col = this.allPurposeScore.whichCol();
            this.needsSaving = true;
            this.lastRowPressed = row;
            this.lastColPressed = col;

            if (pendingPaste) {
                dragMode = DragMode.PASTE;
                pasteCurrentRow = row;
                pasteCurrentCol = col;
                placePasteGhost(pasteCurrentRow, pasteCurrentCol);
                this.keyboard.getKey(row).doNotHighlight(false);
                return;
            }

            if (ctrlDown && !shiftDown) {
                dragMode = DragMode.SELECT;
                selStartRow = row;
                selStartCol = col;
                selEndRow   = row;
                selEndCol   = col;
                selectionActive = true;
                this.turningOn = false;
                mouseSequence = null;
                this.keyboard.getKey(row).doNotHighlight(false);
                return;
            }

            showBeatColTip(col, posX, posY);
            MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
            int moveCurCh = this.mixer.getCurrentChannelOfCurrentTrack();
            int moveCurTr = this.mixer.getCurrentTrackId();
            boolean currentTrackHasNoteHere = sq != null && sq.getPoliNotes().stream()
                    .anyMatch(n -> n.getChannel() == moveCurCh && n.getTrack() == moveCurTr && n.isVisible());
            if (ctrlDown && shiftDown && currentTrackHasNoteHere) {
                // MOVE mode: capture the whole note and prepare for live drag
                int headCol = findNoteHeadCol(row, col);
                int tailCol = findNoteTailCol(row, col);
                moveNoteOrigRow = row;
                moveCurrentRow = row;
                moveNoteOrigHeadCol = headCol;
                moveNoteLength = tailCol - headCol + 1;
                moveCurrentHeadCol = headCol;
                moveClickOffset = col - headCol;
                moveCh = moveCurCh;
                moveTr = moveCurTr;
                captureNoteData(row, headCol, moveNoteLength, moveCh, moveTr);
                dragMode = DragMode.MOVE;
                mouseSequence = null;
                this.turningOn = false;
            } else {
                mouseSequence = new MouseSequence(this);
                int curCh = this.mixer.getCurrentChannelOfCurrentTrack();
                int curTr = this.mixer.getCurrentTrackId();
                boolean currentTrackHasNote = sq != null && sq.getPoliNotes().stream()
                    .anyMatch(n -> n.getChannel() == curCh && n.getTrack() == curTr && n.isVisible());
                if (shiftDown && !ctrlDown) {
                    dragMode = DragMode.ERASE;
                    this.turningOn = false;
                    removeNoteAtCell(row, col);
                } else if (currentTrackHasNote) {
                    dragMode = DragMode.EXTEND_PENDING;
                    this.turningOn = false;
                    extendStartRow = row;
                    extendStartCol = col;
                    // Un clic sobre una nota visible també la fa sonar (es para en deixar anar el botó).
                    applyInstrumentsAt(allPurposeScore.getEffectiveChange(col));   // l'instrument d'aquesta columna
                    this.keyboard.play(row);
                } else {
                    dragMode = DragMode.ADD;
                    this.turningOn = true;
                    addNoteAtCell(row, col);
                    firstNote = this.allPurposeScore.getGridSquare(row, col);
                    lastNote = firstNote;
                    applyInstrumentsAt(allPurposeScore.getEffectiveChange(col));   // l'instrument d'aquesta columna
                    this.keyboard.play(row);
                }
            }
            this.keyboard.getKey(row).doNotHighlight(false);
        }

        /* Check SlideKey. */
        keyId = this.keyboard.whichSlideKey(posX, posY);
        if (keyId != -1) {
            if (this.getAllPurposeScore().getChoice().isSelecting()){
                this.buttons.hideTip();
                this.getAllPurposeScore().getChoice().selectChoice(keyId);
                deactivateSelectingMode();
                this.allPurposeScore.drawCurrentCamInOffscreen();
                this.getUi().getPanel().repinta(true);
                return;
            }
            // En mode bateria el patró de notes no es mostra ni es pot canviar des del teclat:
            // queda intacte (a MyChoice) fins que es torna a música.
            if (isDrumsMode()) return;
            MyXiloKey key = this.keyboard.getKey(keyId);
            MySlide slide = key.getSlide();
            if (slide.isKeyNotSelected()) {
                this.allPurposeScore.getChoice().addKey(key);
                slide.setDimensionsSelected();
                key.setDimensionsSelected();
            } else {
                if (slide.isKeySelected()) {
                    this.allPurposeScore.getChoice().removeKey(key);
                    slide.setDimensionsNotSelected();
                    key.setDimensionsNotSelected();
                }
            }
            this.keyboard.play(keyId);
            this.lastXiloKeyPressed = keyId;
            this.allPurposeScore.updateStripsNKeyboard();
            this.allPurposeScore.setGridColorsHaveChanged(true);
//            this.keyboard.thisAndAncestorsNeedDrawing();
//            this.allPurposeScore.thisAndAncestorsNeedDrawing();
        }

        /* Check MyButton — ja gestionat al principi del mètode. */
        this.drawFull(true);
    }

    /**
     * [CA] Inicia (o reinicia, si canvia de direcció) el temporitzador d'auto-scroll
     * de la càmera mentre s'arrossega una selecció a prop de la vora de la graella.
     * <p>
     * [EN] Starts (or restarts, if the direction changes) the camera auto-scroll
     * timer while a selection is being dragged near the edge of the grid.
     *
     * @param dir [CA] direcció del desplaçament: positiu = dreta, negatiu = esquerra / [EN] scroll direction: positive = right, negative = left
     */
    private void startSelectAutoScroll(int dir) {
        if (selAutoScrollTimer != null && selAutoScrollTimer.isRunning()
                && selAutoScrollDir == dir) return;
        stopSelectAutoScroll();
        selAutoScrollDir = dir;
        selAutoScrollTimer = new Timer(60, e -> doSelectAutoScroll());
        selAutoScrollTimer.start();
    }

    private void stopSelectAutoScroll() {
        if (selAutoScrollTimer != null) {
            selAutoScrollTimer.stop();
            selAutoScrollTimer = null;
        }
    }

    private void doSelectAutoScroll() {
        if (dragMode != DragMode.SELECT) { stopSelectAutoScroll(); return; }
        boolean left = !allPurposeScore.isUseScreenKeyboardRight();
        int initCol = Settings.getInitialCurrentCol(left, allPurposeScore);
        if (selAutoScrollDir > 0) {
            // Scroll dreta: augmentar currentCol mostra columnes posteriors
            // (mateix comportament que onPrevColButtonPressed)
            if (allPurposeScore.getCurrentCol() < allPurposeScore.getNColsBuffer() - 1) {
                allPurposeScore.setCurrentCol(allPurposeScore.getCurrentCol() + 1);
                selEndCol = Math.min(selEndCol + 1, allPurposeScore.getNColsBuffer() - 1);
            }
        } else {
            // Scroll esquerra: disminuir currentCol mostra columnes anteriors
            // (mateix comportament que onNextColButtonPressed)
            if (allPurposeScore.getCurrentCol() > initCol) {
                allPurposeScore.setCurrentCol(allPurposeScore.getCurrentCol() - 1);
                selEndCol = Math.max(selEndCol - 1, 0);
            }
        }
        // Actualitza fila si el ratolí segueix dins del grid verticalment
        double gridLeft  = cam.getScreenX(0);
        double gridRight = gridLeft + cam.getWidth();
        double clampedX  = selAutoScrollDir > 0 ? gridRight - 1 : gridLeft + 1;
        int row = allPurposeScore.whichRow(clampedX, lastSelectDragY);
        if (row != -1) selEndRow = row;
        updateTextOfButtons();
        allPurposeScore.drawCurrentCamInOffscreen();
        getUi().getPanel().repinta(true);
    }

    public void onMouseReleased(double posX, double posY) {
        if (dragMode == DragMode.LYRICS_SELECT) {
            dragMode = DragMode.NONE;
            return;
        }
        /* XiloKey. */
        if (this.lastXiloKeyPressed != -1) {
            this.keyboard.stop(this.lastXiloKeyPressed);
            this.keyboard.getKey(this.lastXiloKeyPressed).doNotHighlight(this.allPurposeScore.isUseScreenKeyboardRight());
            this.lastXiloKeyPressed = -1;
//            this.keyboard.thisAndAncestorsNeedDrawing();
            return;
        }
        /* MyGridSquare. */
        if (this.lastRowPressed != -1) {
            if (dragMode == DragMode.SELECT) {
                stopSelectAutoScroll();
                dragMode = DragMode.NONE;
                this.lastRowPressed = -1;
                this.lastColPressed = -1;
                double tipX = Settings.getScreenWidth() / 2.0;
                double tipY = Settings.getChordFirstRow() * Settings.getRowHeight() + 30;
                this.buttons.showCustomTip(I18n.t("selection.made.tip"), tipX, tipY);
                return;
            }
            if (dragMode == DragMode.PASTE) {
                removePasteGhost(pasteCurrentRow, pasteCurrentCol);
                finalizeHardPaste(pasteCurrentRow, pasteCurrentCol);
                dragMode = DragMode.NONE;
                pendingPaste = false;
                pasteCurrentRow = -1;
                pasteCurrentCol = -1;
                this.lastRowPressed = -1;
                this.lastColPressed = -1;
                refreshAnacrusis();
                return;
            }
            if (dragMode == DragMode.MOVE) {
                int finalRow = moveCurrentRow;
                int finalHeadCol = moveCurrentHeadCol;
                if (finalRow != moveNoteOrigRow || finalHeadCol != moveNoteOrigHeadCol) {
                    MoveNoteEvent event = new MoveNoteEvent(
                            this, moveNoteOrigRow, finalRow, moveNoteOrigHeadCol, finalHeadCol, moveNoteLength,
                            moveCh, moveTr, moveVelocities, moveVisibles, moveMuteds, moveLinkeds, moveDotted);
                    // La lletra va amb la nota: si el cap ha canviat de columna i a
                    // l'origen no n'ha quedat cap altre de la pista (polifonia), la
                    // síl·laba es desplaça. Si la destinació ja en té una, la que
                    // arriba s'esborra (no se'n pisa cap) i l'undo la recupera.
                    if (finalHeadCol != moveNoteOrigHeadCol) {
                        if (!myLyrics.hasNoteHeadAt(moveNoteOrigHeadCol, moveTr)) {
                            for (int v = 1; v <= myLyrics.nombreEstrofes(moveTr); v++) {
                                int clau = MyLyrics.clau(moveTr, v);
                                String lyr = myLyrics.getLyric(moveNoteOrigHeadCol, clau);
                                if (lyr == null) continue;
                                boolean destFree = myLyrics.getLyric(finalHeadCol, clau) == null;
                                event.addLyricMove(clau, moveNoteOrigHeadCol, destFree ? finalHeadCol : -1, lyr);
                                myLyrics.removeLyric(moveNoteOrigHeadCol, clau);
                                if (destFree) myLyrics.setLyric(finalHeadCol, clau, lyr);
                            }
                            myLyrics.drawFullLyricsInOffscreen();
                        }
                    }
                    afegirEvent(event);
                    this.needsSaving = true;
                }
                dragMode = DragMode.NONE;
                moveNoteOrigRow = -1;
                moveCurrentRow = -1;
                moveNoteOrigHeadCol = -1;
                moveNoteLength = 0;
                moveCurrentHeadCol = -1;
                moveCh = -1;
                moveTr = -1;
                moveVelocities = null;
                moveVisibles = null;
                moveMuteds = null;
                moveLinkeds = null;
                this.lastRowPressed = -1;
                this.lastColPressed = -1;
                return;
            }
            if (dragMode == DragMode.ADD && firstNote != null) {
                // Unlink the leftmost note (head); when dragging left, lastNote is leftmost.
                MyGridSquare head = (lastNote != null && lastNote.getScoreCol() < firstNote.getScoreCol())
                        ? lastNote : firstNote;
                if (head != firstNote) linkNoteAtCell(firstNote);  // firstNote no és el head → linked
                unlinkNoteForUndo(head);
            } else if (dragMode == DragMode.EXTEND_LEFT && firstNote != null) {
                // Unlink firstNote only if it wasn't already linked before the drag started.
                // If it was already linked (part of a pre-existing chain), keep it linked.
                if (!firstNoteWasLinkedBeforeDrag) {
                    unlinkNoteForUndo(firstNote);
                }
            }

            MyGridSquare wasFirstNote = firstNote;
            DragMode wasDragMode = dragMode;
            firstNote = null;
            lastNote = null;
            firstNoteWasLinkedBeforeDrag = false;

            if (mouseSequence != null && !mouseSequence.isEmpty()) {
                this.afegirEvent(mouseSequence);
                this.needsSaving = true;
            }
            mouseSequence = null;

            // Autocorrect: straighten diagonal ADD drag into a horizontal line.
            if (Settings.isAutoCorrect() && wasDragMode == DragMode.ADD && wasFirstNote != null) {
                int acRow = this.allPurposeScore.whichRow(posX, posY);
                int acCol = this.allPurposeScore.whichCol();
                if (acCol == -1 && this.lastColPressed != -1) {
                    acCol = this.lastColPressed;
                    acRow = this.lastRowPressed;
                }
                if (acCol != -1) {
                    int fcol = wasFirstNote.getScoreCol();
                    int frow = wasFirstNote.getScoreRow();
                    this.undo();
                    mouseSequence = new MouseSequence(this);
                    int step = (acCol >= fcol) ? 1 : -1;
                    MyGridSquare acFirst = null;
                    MyGridSquare acLast = null;
                    for (int c = fcol; c != acCol + step; c += step) {
                        // Només afegir on no hi hagi ja nota del track actual:
                        // reescriure-hi a sobre duplicava el SubSquare i la nota
                        // que hi havia abans quedava per sota de la nova.
                        if (!currentTrackHasNoteAt(frow, c)) addNoteAtCell(frow, c);
                        acLast = this.allPurposeScore.getGridSquare(frow, c);
                        if (acFirst == null) {
                            acFirst = acLast;
                        } else {
                            linkNoteAtCell(acLast);
                        }
                    }
                    MyGridSquare acHead = (step == 1) ? acFirst : acLast;
                    if (step == -1 && acFirst != null && acFirst != acHead) linkNoteAtCell(acFirst);
                    if (acHead != null) unlinkNoteForUndo(acHead);
                    if (mouseSequence != null && !mouseSequence.isEmpty()) {
                        this.afegirEvent(mouseSequence);
                        this.needsSaving = true;
                    }
                    mouseSequence = null;
                    firstNote = null;
                    lastNote = null;
                }
            }

            dragMode = DragMode.NONE;
            extendStartRow = -1;
            extendStartCol = -1;
            refreshAnacrusis();

            this.keyboard.stop(lastRowPressed);
            this.keyboard.getKey(this.lastRowPressed).doNotHighlight(this.allPurposeScore.isUseScreenKeyboardRight());
            this.lastRowPressed = -1;
            this.lastColPressed = -1;
            this.buttons.hideTip();
            lastTipGridBeatCol = -1;
            lastTipButton = -1;
            return;
        }
        /* MyButton. */
        if (this.lastButtonPressed != -1) {
            this.buttons.onButtonRelesased(this.lastButtonPressed);
            this.lastButtonPressed = -1;
            this.buttons.setModified(true);
            // Un sol pas d'undo per gest de Spd+/-/Vol+/-, no un per increment.
            commitMarkGesture();
        }
        this.drawFull(true);
    }

//    /**
//     * On mouse dragged, ...
//     *
//     * @param posX
//     * @param posY
//     */
//    public void onMouseDragged_old(double posX, double posY) {
//        /* Check MyGridSquare. */
//        int row = this.allPurposeScore.whichRow(posX, posY);
//        int col = this.allPurposeScore.whichCol();
//        boolean linked = true;
//        if (this.lastRowPressed != -1) {
//            if (this.lastRowPressed != row) {
//                this.keyboard.stop(this.lastRowPressed);
//                this.keyboard.getKey(this.lastRowPressed).doNotHighlight(this.allPurposeScore.isUseScreenKeyboardRight());
//                linked = false;
//            }
//        }
//        if (row != -1) {
//            this.lastRowPressed = row;
//            if (this.turningOn) {
//                this.allPurposeScore.getGrid()[row][col].addNote(this.mixer.getCurrentChannelOfCurrentTrack(), SoundWithMidi.getCurrentTrackId(), SoundWithMidi.getCurrentKeyboardVelocity(), false, linked);
//                this.allPurposeScore.setOn(row, col);
//                this.keyboard.getKey(row).doNotHighlight(false);
//                this.keyboard.play(row);
//            } else {
//                this.allPurposeScore.getGrid()[row][col].removeNote(this.mixer.getCurrentChannelOfCurrentTrack(), SoundWithMidi.getCurrentTrackId());
//                this.allPurposeScore.setOff(row, col);
//            }
//        }
//    }
//
    public void onMouseDragged(double posX, double posY) {
        if (dragMode == DragMode.NONE) return;

        if (dragMode == DragMode.LYRICS_SELECT) {
            int col = this.myLyrics.whichCol(posX, posY);
            if (col != -1) {
                this.myLyrics.extendSelection(col);
                this.drawFull(true);
            }
            return;
        }

        if (dragMode == DragMode.SELECT) {
            lastSelectDragY = posY;
            double gridLeft  = cam.getScreenX(0);
            double gridRight = gridLeft + cam.getWidth();
            boolean outsideLeft  = posX < gridLeft;
            boolean outsideRight = posX > gridRight;

            if (outsideLeft || outsideRight) {
                // Actualitza la fila si el ratolí segueix dins del grid verticalment
                int newRow = this.allPurposeScore.whichRow(
                        outsideLeft ? gridLeft + 1 : gridRight - 1, posY);
                if (newRow != -1) selEndRow = newRow;
                startSelectAutoScroll(outsideRight ? +1 : -1);
            } else {
                stopSelectAutoScroll();
                int newRow = this.allPurposeScore.whichRow(posX, posY);
                int newCol = this.allPurposeScore.whichCol();
                if (newRow == -1 || newCol == -1) return;
                showBeatColTip(newCol, posX, posY);
                selEndRow = newRow;
                selEndCol = newCol;
                this.drawFull(true);
            }
            return;
        }

        if (dragMode == DragMode.PASTE) {
            int newRow = this.allPurposeScore.whichRow(posX, posY);
            if (newRow == -1) newRow = pasteCurrentRow;
            int newCol = this.allPurposeScore.whichCol();
            if (newCol == -1) return;
            showBeatColTip(newCol, posX, posY);
            if (newRow == pasteCurrentRow && newCol == pasteCurrentCol) return;
            removePasteGhost(pasteCurrentRow, pasteCurrentCol);
            pasteCurrentRow = newRow;
            pasteCurrentCol = newCol;
            placePasteGhost(pasteCurrentRow, pasteCurrentCol);
            this.drawFull(true);
            return;
        }

        if (dragMode == DragMode.MOVE) {
            int newRow = this.allPurposeScore.whichRow(posX, posY);
            if (newRow == -1) newRow = moveCurrentRow; // clamp to current if outside grid rows
            int col = this.allPurposeScore.whichCol();
            if (col == -1) return;
            showBeatColTip(col, posX, posY);
            int newHeadCol = col - moveClickOffset;
            newHeadCol = Math.max(0, newHeadCol);
            int gridWidth = this.allPurposeScore.getGrid()[newRow].length;
            newHeadCol = Math.min(newHeadCol, gridWidth - moveNoteLength);
            if (newRow == moveCurrentRow && newHeadCol == moveCurrentHeadCol) return;
            removeTempNote(moveCurrentRow, moveCurrentHeadCol);
            placeTempNote(newRow, newHeadCol);
            moveCurrentRow = newRow;
            moveCurrentHeadCol = newHeadCol;
            this.drawFull(true);
            return;
        }

        /* Check MyGridSquare. */
        int row = this.allPurposeScore.whichRow(posX, posY);
        int col = this.allPurposeScore.whichCol();

        if (row == -1 || col == -1) return;
        showBeatColTip(col, posX, posY);
        if (row == lastRowPressed && col == lastColPressed) return;

        // Interpolate gaps between last and current position
        int lastIntermediateRow = this.lastRowPressed != -1 ? this.lastRowPressed : row;
        if (this.lastRowPressed != -1) {
            if (lastRowPressed != row || lastColPressed != col) {
                lastIntermediateRow = interpolateCells(lastRowPressed, lastColPressed, row, col);
            }
        }

        boolean right = this.allPurposeScore.isUseScreenKeyboardRight();
        if (lastIntermediateRow != row) {
            this.keyboard.stop(lastIntermediateRow);
            this.keyboard.getKey(lastIntermediateRow).doNotHighlight(right);
        }

        this.lastRowPressed = row;
        this.lastColPressed = col;

        processDragCell(row, col);

        this.drawFull(true);
    }

    public void onDoubleClick(double posX, double posY){
        // Doble clic sobre una marca de canvi: editar-la (el clic previ ja l'ha
        // seleccionada des d'onMousePressed).
        if (selectedMarkKind != null) {
            editSelectedMark();
            return;
        }
        int row = this.allPurposeScore.whichRow(posX, posY);
        int col = this.allPurposeScore.whichCol();
        if (row == -1 || col == -1) return;
        MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
        if (sq == null) return;
        int curCh = this.mixer.getCurrentChannelOfCurrentTrack();
        int curTr = this.mixer.getCurrentTrackId();
        boolean hasLinkedNote = sq.getPoliNotes().stream()
            .anyMatch(n -> n.getChannel() == curCh && n.getTrack() == curTr && n.isVisible() && n.isLinked());
        if (!hasLinkedNote) return;
        int vel = SoundWithMidi.getCurrentKeyboardVelocity();
        boolean wasMuted = !sq.isSqAudible();
        boolean wasDotted = this.mixer.getCurrentTrack().isDotted();
        mouseSequence = new MouseSequence(this);
        sq.unlinkNote(curCh, curTr, vel, true, wasMuted, false, wasDotted);
        mouseSequence.addLinkChange(sq, curCh, curTr, vel, true, wasMuted, wasDotted, true, false);
        afegirEvent(mouseSequence);
        mouseSequence = null;
        this.needsSaving = true;
    }
    
    /**
     * [CA] Actualment no fa res: reservat per a una futura gestió del clic dret
     * (a diferència de {@code onMousePressed}, que sí que gestiona clic esquerre).
     * <p>
     * [EN] Currently a no-op: reserved for future right-click handling (unlike
     * {@code onMousePressed}, which does handle the left click).
     *
     * @param posX [CA] coordenada X del ratolí / [EN] mouse X coordinate
     * @param posY [CA] coordenada Y del ratolí / [EN] mouse Y coordinate
     */
    public void onRightMousePressed(double posX, double posY) {
    }

    /**
     * [CA] Actualment no fa res: reservat per a una futura gestió de l'alliberament
     * del clic dret.
     * <p>
     * [EN] Currently a no-op: reserved for future right-click-release handling.
     *
     * @param posX [CA] coordenada X del ratolí / [EN] mouse X coordinate
     * @param posY [CA] coordenada Y del ratolí / [EN] mouse Y coordinate
     */
    public void onRightMouseReleased(double posX, double posY) {
    }

    public void onRightMouseDragged(double posX, double posY) {
    }
    
    private int lastTipButton = -1;
    private int lastTipKeyRow = -1;
    private int lastTipGridBeatCol = -1;
    /**
     * [CA] Tipus de la marca que va generar el tip visible. Cal recordar-lo
     * perquè les quatre marques inicials són totes a la columna 0: mirant només
     * la columna, passar d'una a l'altra no refrescava el tip.
     * <p>
     * [EN] Kind of the mark that produced the visible tooltip. Needed because
     * the four initial marks all sit at column 0: looking only at the column,
     * moving from one to another did not refresh the tooltip.
     */
    private MyChordSymbolLine.MarkKind lastTipMarkKind = null;
    private String lastTipMarkToken = null;

    public void onMouseMoved(double posX, double posY) {
        if (clipboardTipVisible) return;
        MyChordSymbolLine.MarkBox hoverMark = this.myChordSymbolLine.whichMark(posX, posY);
        int button = this.buttons.whichButton(posX, posY);
        if (button != -1) {
            if (button != lastTipButton) {
                this.buttons.hideTip();
                this.buttons.showTip(button, posX, posY);
                lastTipButton = button;
                lastTipKeyRow = -1;
                lastTipMarkKind = null;
            }
        } else if (isChordFormatButtonClick(posX, posY)) {
            if (lastTipButton != -2) {
                this.buttons.hideTip();
                this.buttons.showCustomTip(I18n.t("myChordSymbolLine.formatBtn.tip"),
                        (int) posX + 5,
                        (int)(posY + Settings.getRowHeight()));
                lastTipButton = -2;
                lastTipKeyRow = -1;
                lastTipMarkKind = null;
            }
        } else if (isLyricsBox(posX, posY)) {
            if (lastTipButton != -10) {
                this.buttons.hideTip();
                this.buttons.showCustomTip(I18n.t("lyrics.menu.tip"), (int) posX + 5,
                        (int) (posY + Settings.getRowHeight()));
                lastTipButton = -10;
                lastTipKeyRow = -1;
                lastTipMarkKind = null;
            }
        } else if (hoverMark != null) {
            // Marca de canvi: el seu tip (què és i quant val)
            MyChordSymbolLine.MarkBox mark = hoverMark;
            if (lastTipButton != -8 || lastTipKeyRow != mark.col
                    || lastTipMarkKind != mark.kind
                    || !java.util.Objects.equals(lastTipMarkToken, mark.token)) {
                this.buttons.hideTip();
                // Sota el cursor, com el tip de la graella: la variant de dos
                // arguments el col·loca damunt de la marca i el popup es menjava el clic.
                this.buttons.showCustomTip(
                        markTipText(mark),
                        (int) posX + 12,
                        (int) (posY + Settings.getRowHeight()));
                lastTipButton = -8;
                lastTipKeyRow = mark.col;
                lastTipMarkKind = mark.kind;
                lastTipMarkToken = mark.token;
            }
        } else if (isMarksLaneArea(posX, posY)) {
            // Franja de marques, fora de cap marca: només té un tip general (no admet cap entrada). Sota el
            // cursor, perquè el popup no es mengi el clic.
            if (lastTipButton != -9) {
                this.buttons.hideTip();
                this.buttons.showCustomTip(
                        I18n.t("myChordSymbolLine.marks.tip"),
                        (int) posX + 12,
                        (int) (posY + Settings.getRowHeight()));
                lastTipButton = -9;
                lastTipKeyRow = -1;
                lastTipMarkKind = null;
            }
        } else if (myChordSymbolLine.whichCol(posX, posY) != -1) {
            if (lastTipButton != -3) {
                this.buttons.hideTip();
                this.buttons.showCustomTip(I18n.t("myChordSymbolLine.chord.tip"), posX, posY);
                lastTipButton = -3;
                lastTipKeyRow = -1;
                lastTipMarkKind = null;
            }
        } else {
            int keyRow = this.keyboard.whichKey(posX, posY);
            if (keyRow != -1) {
                if (lastTipButton != -4 || lastTipKeyRow != keyRow) {
                    MyXiloKey key = this.keyboard.getKey(keyRow);
                    this.buttons.hideTip();
                    String keyTip;
                    if (isDrumsMode()) {
                        int drumMidi = ToneRange.getDrumMidi(keyRow);
                        keyTip = (drumMidi >= 0) ? ToneRange.getDrumFullName(drumMidi) : "";
                    } else {
                        MyTrack currentTrack = this.mixer.getCurrentTrack();
                        int dispOff = (currentTrack != null) ? currentTrack.getDisplayOffset() : 0;
                        int realMidi = key.getMidi() - dispOff;
                        String visualName = key.getNoteName();
                        String nameOnly = visualName.replaceAll("-?[0-9]+$", "");
                        int visualOctave = Integer.parseInt(visualName.substring(nameOnly.length()));
                        String realNoteName = nameOnly + (visualOctave - dispOff / 12);
                        keyTip = realNoteName + " (" + realMidi + ")";
                    }
                    this.buttons.showCustomTip(keyTip,
                            (int)(posX + 2 * Settings.getColWidth()), (int) posY);
                    lastTipButton = -4;
                    lastTipKeyRow = keyRow;
                }
            } else if (this.keyboard.whichSlideKey(posX, posY) != -1) {
                if (lastTipButton != -5) {
                    this.buttons.hideTip();
                    this.buttons.showCustomTip(I18n.t("myXiloKey.slide.tip"),
                            (int)(posX + 2 * Settings.getColWidth()), (int) posY);
                    lastTipButton = -5;
                    lastTipKeyRow = -1;
                    lastTipMarkKind = null;
                }
            } else if (this.myLyrics != null && this.myLyrics.contains(posX, posY)) {
                if (lastTipButton != -6) {
                    this.buttons.hideTip();
                    int lyricsBottom = (int)(this.myLyrics.getScreenPosY() + this.myLyrics.getHeight()) + 3;
                    this.buttons.showCustomTip(I18n.t("myLyrics.tip"), (int) posX, lyricsBottom);
                    lastTipButton = -6;
                    lastTipKeyRow = -1;
                    lastTipMarkKind = null;
                }
            } else if (this.allPurposeScore.whichRow(posX, posY) != -1) {
                if (lastTipButton != -7) {
                    this.buttons.hideTip();
                    // +6 i no +3: deixa marge perquè el tip desaparegui abans que
                    // el cursor arribi a la barra d'eines del sistema.
                    int gridBottom = (int)(this.allPurposeScore.getScreenPosY() + this.allPurposeScore.getHeight()) + 6;
                    this.buttons.showCustomTip(I18n.t("myGridScore.tip"), (int) posX, gridBottom);
                    lastTipButton = -7;
                    lastTipKeyRow = -1;
                    lastTipMarkKind = null;
                    lastTipGridBeatCol = -1;
                }
            } else {
                if (lastTipButton != -1) {
                    this.buttons.hideTip();
                    lastTipButton = -1;
                    lastTipKeyRow = -1;
                    lastTipMarkKind = null;
                    lastTipGridBeatCol = -1;
                }
            }
        }
        this.drawFull(true);
    }

    /** Returns the last intermediate row processed (or startRow if none). */
    private int interpolateCells(int startRow, int startCol, int endRow, int endCol) {
        boolean right = this.allPurposeScore.isUseScreenKeyboardRight();
        int stepCount = Math.max(Math.abs(endRow - startRow), Math.abs(endCol - startCol));
        int intermediateRow = startRow;
        int intermediateCol = startCol;
        int prevRow;
        for (int i = 1; i < stepCount; i++) {
            prevRow = intermediateRow;
            intermediateRow = startRow + i * (endRow - startRow) / stepCount;
            intermediateCol = startCol + i * (endCol - startCol) / stepCount;
            if (intermediateRow != prevRow) {
                this.keyboard.stop(prevRow);
                this.keyboard.getKey(prevRow).doNotHighlight(right);
            }
            processDragCell(intermediateRow, intermediateCol);
        }
        return intermediateRow;
    }

    public void onDemoButtonPressed() {
        System.out.println("Demo button pressed!");
    }

    public void onDemoButton2Pressed() {
        System.out.println("Demo button 2 pressed!");
    }

    public void play() {
        if (this.cam.isPlaying()) {
            return; // Evita múltiples fils
        }
//        this.cam.play();
//        if (playScoreColAtPlayBar()) {
//            cam.updateCurrentCol();
//            this.updateTextOfButtons();
//        }

        //this.getCam().setPlaying(true);
        cam.setPlaying(true); // opcional: pot activar dibuix
        //cam.getTimer().reset();
        // La doble barra (stopCol) es recalcula NOMÉS en reproduir i en desar:
        // durant l'edició es queda quieta i no interfereix amb la navegació.
        allPurposeScore.updateStopMarker();
        // Amb marques de repetició, l'ordre de les columnes el diu el pla.
        final RepeatPlan pla = getRepeatPlan();
        final int voltaInicial = myLyrics.getEstrofa();
        int metroBufSize = allPurposeScore.getStopCol() + Settings.getnColsBeat() * allPurposeScore.getNumBeatsMeasure() + 2;
        boolean[] metroIsBeat    = new boolean[metroBufSize];
        boolean[] metroIsMeasure = new boolean[metroBufSize];
        allPurposeScore.computeBeatMeasureLines(metroBufSize, metroIsBeat, metroIsMeasure);
        Thread playbackThread = new Thread(() -> {
            // Warmup de l'àudio: si fa més de 30 s que no s'ha reproduït res,
            // el driver d'àudio pot estar en repòs i introduir ~2 compassos de
            // latència inicial. Tocar una nota inaudible (vel=1, canal de percussió)
            // premia el pipeline i el sleep dona temps al driver a despertar-se.
            long idleNanos = System.nanoTime() - lastPlayEndNanos;
            if (lastPlayEndNanos == 0 || idleNanos > 30_000_000_000L) { // > 30 s
                SoundWithMidi.playMetronomeTick(SoundWithMidi.METRONOME_NOTE_WEAK, 1);
                try { Thread.sleep(250); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
            }
            long nextStep = System.nanoTime();
            int pos = -1, volta = 0;
            boolean fiDeRuta = false;
            // long nanosPerStep = (long) MyTempo.getNanosPerSquareGrid(); // o calcula-ho
//            Utilities.printOutWithPriority(true,"MyController::play():");

            while (this.getCam().isPlaying()) {
                int camPBar = cam.getPlayBar();
//                System.out.println(allPurposeScore.getDelay(!allPurposeScore.isUseScreenKeyboardRight()));
                int col = allPurposeScore.getScoreCol(camPBar)+allPurposeScore.getDelay(!allPurposeScore.isUseScreenKeyboardRight());

                // L'instrument de la marca vigent a aquesta columna, ABANS de fer-la sonar.
                applyInstrumentsAt(allPurposeScore.getEffectiveChange(Math.max(0, col)));
                int seguent = col + 1;
                if (pla != null && !fiDeRuta) {
                    if (pos < 0 || pla.columna(pos) != col) pos = pla.posicio(col, volta > 0 ? volta : voltaInicial);
                    if (pos >= 0) {
                        if (volta != pla.volta(pos)) {
                            volta = pla.volta(pos);
                            final int v = volta;
                            SwingUtilities.invokeLater(() -> { if (cam.isPlaying()) myLyrics.setVoltaQueSona(v); });
                        }
                    }
                }
                boolean played = !fiDeRuta && allPurposeScore.playScoreCol(col);
                if (pla != null && pos >= 0) {
                    pos++;
                    if (pos < pla.llargada()) seguent = pla.columna(pos);
                    else fiDeRuta = true;
                }
                if (!played) {
                    volta = 0;      // ha acabat sola: es torna a veure la volta triada
                    stop();
                    buttons.stopPlayButton();
                    this.keyboard.stopAll();
                    SwingUtilities.invokeLater(() -> {
                        updateTextOfButtons();
                        this.getUi().getPanel().repinta(true);
                    });
                    break;
                }

                if (seguent == col + 1) {
                    cam.updateCurrentCol();
                } else {
                    // Salt: la vista va a la columna on continua la música.
                    allPurposeScore.setCurrentCol(allPurposeScore.getCurrentCol() + seguent - col);
                    cam.updateCurrentPage();
                    allPurposeScore.updateColorsAt(col);
                }
                //this.allPurposeScore.setDrawNewCol(true);// potser cal sincronització amb el fil de dibuix
                // applyChangesAt síncron: cal que s'executi abans de getNanosPerSquareGrid()
                // perquè les marques de tempo del changeMap actualitzin playbackTempo a temps.
                applyChangesAt(getEditingCol());
                // La vista llisca d'aquesta columna a la següent mentre dura el
                // pas: comença quan ha sonat (nextStep) i dura el que dura el pas.
                cam.markStep(nextStep, MyTempo.getNanosPerSquareGrid());
                if (Settings.isMetronome()) {
                    int scoreColAtPlayBar = allPurposeScore.getScoreCol(camPBar);
                    if (scoreColAtPlayBar >= 0 && scoreColAtPlayBar < metroIsBeat.length && metroIsBeat[scoreColAtPlayBar]) {
                        if (metroIsMeasure[scoreColAtPlayBar]) {
                            SoundWithMidi.playMetronomeTick(SoundWithMidi.METRONOME_NOTE_STRONG, 100); // Claves — inici de compàs
                        } else {
                            SoundWithMidi.playMetronomeTick(SoundWithMidi.METRONOME_NOTE_WEAK,   70);  // Low Wood Block — beat
                        }
                    }
                }
                // Resta de la UI asíncrona: no bloquejar el fil de timing.
                SwingUtilities.invokeLater(() -> {
                    updateTextOfButtons();      // crida applyChangesAt de nou (idempotent)
                    getUi().getPanel().repinta(true);
                });

                nextStep += (long) MyTempo.getNanosPerSquareGrid();
                // Sleep fins a ~1.5 ms abans del deadline, després spin-wait precís.
                // Thread.sleep() a Windows arrodoneix sempre cap amunt (biaix +0.5–1 ms/col);
                // el spin-wait final elimina aquest biaix sistemàtic sense cost significatiu.
                long waitNanos = nextStep - System.nanoTime();
                if (waitNanos > 1_500_000L) {
                    try {
                        Thread.sleep((waitNanos - 1_500_000L) / 1_000_000L);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
                while (System.nanoTime() < nextStep) {
                    Thread.onSpinWait();
                }
            }
            lastPlayEndNanos = System.nanoTime();
            if (pla != null) {
                // En pausa es queda a la volta on era, perquè en reprendre hi continuï.
                final int v = volta;
                SwingUtilities.invokeLater(() -> {
                    myLyrics.setVoltaQueSona(0);
                    if (v > 0 && v != myLyrics.getEstrofa()) myLyrics.setEstrofa(v);
                    getUi().getPanel().repinta(true);
                });
            }
        });
        playbackThread.start();

        // Fotogrames: mentre dura el play, la càmera es repinta uns 60 cops per
        // segon amb la posició fraccionària (MyCamera.getViewPos), i la
        // partitura llisca a velocitat constant en lloc de saltar una columna a
        // cada pas. Només es repinta el rectangle de la càmera; el fil de
        // reproducció segueix repintant-ho tot un cop per pas, com abans.
        Timer frameTimer = new Timer(Settings.PLAY_FRAME_PERIOD_MS, null);
        frameTimer.addActionListener(e -> {
            if (!cam.isPlaying()) {
                frameTimer.stop();
                return;
            }
            getUi().getPanel().repintaRegio(cam.getDrawBounds());
        });
        frameTimer.start();
    }
//  ── old_play (codi comentat) ──────────────────────────────────────────────────

//    public void old_play_desglossat_2() {
//                long nanosPerSquare = (long) Math.floor(MyTempo.getNanosPerSquareGrid());
//                long sleepTime = nanosPerSquare - this.cam.getTimer().elapsedNanos();
//                if (sleepTime > 0) {
//                    Utilities.printOutWithPriority(10,"MyController::play(): sleeping " + sleepTime);
//                    try {
//                        Thread.sleep(sleepTime / 1_000_000, (int) (sleepTime % 1_000_000));
//                    } catch (InterruptedException e) {
//                        break;
//                    }
//                } else {
//                    Utilities.printOutWithPriority(1,"MyController::play(): NOT sleeping ");
//                }
//                long residualTime = nanosPerSquare - this.cam.getTimer().elapsedNanos();
//                Utilities.printOutWithPriority(1,"MyController::play(): residual time = " + residualTime);
//                cam.getTimer().reset();
//
//
////                nextStep += (long) MyTempo.getNanosPerSquareGrid();
////                long sleepTime = nextStep - System.nanoTime();
//

//    public void old_play_desglossat() {
//        this.cam.play();
////        if (playScoreColAtPlayBar()) {
//
//        int camPBar = cam.getPlayBar();
//        int col = allPurposeScore.getScoreCol(camPBar);
//        boolean played = allPurposeScore.playScoreCol(col);
////        return played;
//
//        if (played) {
//            cam.updateCurrentCol();
//        } else {
//            this.stop();
//            this.buttons.stopPlayButton();
//        }
//        this.updateTextOfButtons();
//    }
//    public void old_play() {
////        System.out.println("MyController::play: tempo = "+MyTempo.getTempo()+", m/Sq = "+MyTempo.getNanosPerSquareGrid()+" = "+(60000/(MyTempo.getTempo()*Settings.getnColsBeat())));
////        System.out.println("MyController::play: tempo = "+MyTempo.getTempo()+", m/Sq = "+MyTempo.getNanosPerSquareGrid()+", nCB = "+Settings.getnColsBeat());
////        MyTempo.checkTempo();
//        this.cam.play();
//        if (playScoreColAtPlayBar()) {
//            cam.updateCurrentCol();
//        } else {
//            this.stop();
//            this.buttons.stopPlayButton();
//        }
//        this.updateTextOfButtons();
//    }
//
    public void pause() {
//        BackgroundChordPlayer bkgr = this.allPurposeScore.getBackgroundChordPlayer();
//        if (bkgr.isPlaying()) {
//            bkgr.pause();
//        }

        this.cam.stop();
        this.keyboard.stopAll();
        this.allPurposeScore.stopAll();
    }

    public void stop() {
        this.getCam().setPlaying(false);
//        cam.stop();
//        buttons.stopPlayButton();
//        BackgroundChordPlayer bkgr = this.allPurposeScore.getBackgroundChordPlayer();
//        if (bkgr.isPlaying()) {
//            bkgr.stop();
//        }
        this.cam.stop();
        this.keyboard.stopAll();
        this.allPurposeScore.stopAll();
    }

    public void transpose(int step) {
        pilaEvents.afegirEvent(new dodecagraphone.teclesControl.TransposeEvent(this, step));
        transposeWithoutUndo(step);
    }

    public void transposeWithoutUndo(int step) {
        this.allPurposeScore.transpose(step);
        this.needsSaving = true;
        this.updateTextOfButtons();
        this.myChordSymbolLine.setNeedsDrawing(true);
        this.myChordSymbolLine.drawFullChordLineInOffscreen();
        this.allPurposeScore.drawFullGridinOffscreen();
        this.getUi().getPanel().repinta(true);
    }

    public boolean isDrumsMode() {
        // mixer pot ser null mentre es construeix el teclat (resetDimensions el consulta)
        return drumsMode || (mixer != null && mixer.getCurrentChannelOfCurrentTrack() == 9);
    }

    public void setDrums(boolean drumsOn) {
        this.drumsMode = drumsOn;
        if (drumsOn) {
            lastMelodyTrackId = mixer.getCurrentTrackId();
            mixer.setCurrentTrack(mixer.getDrumsTrackId());
        } else {
            mixer.setCurrentTrack(lastMelodyTrackId);
        }
        mixer.refreshMixer();
        updateTextOfButtons();
        this.allPurposeScore.drawCurrentCamInOffscreen();
        redrawChordLine();
    }

    private void showBeatColTip(int scoreCol, double posX, double posY) {
        int[] mbc = this.allPurposeScore.getMeasureAndBeatAt(scoreCol);
        int beatCol = mbc[2] + 1;
        if (lastTipGridBeatCol != beatCol) {
            this.buttons.hideTip();
            this.buttons.showCustomTip(I18n.f("grid.cursor.beatCol", beatCol, Settings.getnColsBeat()),
                    (int)(posX + 15), (int)(posY - 10));
            lastTipGridBeatCol = beatCol;
        }
    }

    private void resetDrumsMode() {
        drumsMode = false;
        lastMelodyTrackId = 0;
    }

    public void setStrips(boolean penta) {
        this.allPurposeScore.setUsePentagramaStrips(penta);
        this.allPurposeScore.updateStripsNKeyboard(penta);
    }

    public void onDrumsButtonPressed(MyButton togg) {
        if (togg.isPressed()) {
            this.setDrums(true);
        } else {
            this.setDrums(false);
        }
    }

    public void onPentaVsChoiceButtonPressed(MyButton togg) {
        if (togg.isPressed()) {
            this.setStrips(false); // False = setPressed strips on selected notes
//            this.keyboard.setShowChoice(false);
        } else {
            this.setStrips(true); // True = setPressed pentagram strips
//            this.keyboard.setShowChoice(true);
        }
        this.allPurposeScore.setGridColorsHaveChanged(true);

    }

    public void onLeftVsRightButtonPressed(MyButton togg) {
        if (togg.isPressed()) {
            this.setScreenKeyboardRight(true);
        } else {
            this.setScreenKeyboardRight(false);
        }
        boolean show = this.keyboard.isShowChoice();
//        this.screen.remove(keyboard);
//        this.keyboard = new MyXiloKeyboard(Settings.getFirstColKeyboard(), Settings.getFirstRowKeyboard(), Settings.getnColsKeyboard(), 
//                Settings.getnRowsKeyboard(), this.allPurposeScore.isUseScreenKeyboardRight(), this.screen, this, show);
//        this.screen.add(keyboard);
        this.keyboard.setShowChoice(show);
        this.buttons.stopPlayButton();
    }

    public void onNamesVsHideButtonPressed(MyButton togg) {
        if (togg instanceof MyCircularButton) {
            int mode = ((MyCircularButton) togg).getStateIndex();
            this.getAllPurposeScore().setNoteDisplayMode(mode);
        }
    }

    public void onAbsoluteVsMobileDoButtonPressed(MyButton togg) {
//        System.out.println("onAbsoluteVsMobileDoButtonPressed: " + togg.isPressed());
        if (togg.isPressed()) {
            ToneRange.setMovileDo(true);
        } else {
            ToneRange.setMovileDo(false);
        }
    }

    /**
     * [CA] Botó «Tema»: passa al tema següent de la carpeta {@code temes} (circular) i ho repinta
     * tot en viu. No desa res al config: el {@code tema} del config és només l'inicial.
     * <p>
     * [EN] Theme button: switches to the next theme in the themes folder (circular) and
     * repaints everything. The config is not touched.
     */
    public void onThemeButtonPressed(MyButton togg) {
        if (togg != null) togg.setPressed(false);
        String nouTema = dodecagraphone.ui.Tema.seguent();
        // El tema triat es desa al config.properties: és el que s'obrirà la propera vegada.
        try {
            AppConfig.get().set(dodecagraphone.ui.Tema.CLAU_CONFIG, nouTema);
            AppConfig.get().save();
        } catch (Exception ex) {
            System.err.println("No s'ha pogut desar el tema al config: " + ex.getMessage());
        }
        DrawKit.recarrega();
        ColorSets.initColors();
        // El L&F torna les fonts de Swing al seu valor: es tornen a ampliar amb l'escala del tema nou.
        try {
            javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        I18n.applySwingDefaults();
        DrawKit.ampliaFontsDeSwing();
        // Els components guarden alguns colors calculats d'avançada: es tornen a calcular.
        this.myChordSymbolLine.invalidateFontCaches();
        this.keyboard.refreshAppearance();
        this.buttons.refreshAppearance();
        this.allPurposeScore.refreshAppearance();
        this.allPurposeScore.drawFullGridinOffscreen();
        this.myChordSymbolLine.setNeedsDrawing(true);
        this.myChordSymbolLine.drawFullChordLineInOffscreen();
        this.myLyrics.setNeedsDrawing(true);
        this.myLyrics.drawFullLyricsInOffscreen();
        this.updateTextOfButtons();
        this.drawFull(true);
        if (getUi() != null && getUi().getPanel() != null) getUi().getPanel().repinta(true);
    }

    public void onHelpButtonPressed(MyButton togg){
        java.awt.Frame owner = (java.awt.Frame) javax.swing.SwingUtilities.getWindowAncestor(this.getUi().getPanel());
        dodecagraphone.ui.MyHelpDialog.show(owner, resolveHelpAnchor());
        if (togg != null) togg.setPressed(false);
    }

    private String resolveHelpAnchor() {
        if (this.mixer.isMixerVisible())                          return "mixer";
        if (this.selectionActive)                                 return "selection";
        if (this.allPurposeScore.getChoice().isSelecting())       return "pattern";
        if (this.isDrumsMode())                                   return "mixer";
        return "top";
    }

    public void onTipsButtonPressed(MyButton togg) {
        Settings.setTipsVisible(!togg.isPressed());
        if (togg.isPressed()) {
            this.buttons.hideTip();
        }
    }
    
    public void onExportButtonPressed(MyButton togg) {
        System.out.println("MyController::onExportButtonPressed()");
        SVGandPDF svg = new SVGandPDF(this);
        try {
            String fitxer = MyDialogs.seleccionaFitxerEscriptura(null, "export.svg", "svg");
            if (fitxer == null || "".equals(fitxer)) {
                return;
            }
            File file = new File(fitxer);
            if (file.exists()) {
                int resposta = JOptionPane.showConfirmDialog(
                        null,
                        I18n.t("file.overwrite"),
                        I18n.t("MyController.dialog.confirm.title"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (resposta == JOptionPane.NO_OPTION) {
                    return;
                }
            }
            svg.printSvg(file, (int) this.screen.getWidth(), (int) screen.getHeight());
        } catch (IOException ex) {
            System.out.println(ex.getMessage());
        }
        if (togg!=null) togg.setPressed(false);
    }

    /**
     * [CA] Genera el PDF de la partitura. Si la partitura és buida (ni notes ni
     * acords), pregunta si es vol un dodecagrama en blanc i, si es respon que
     * sí, l'orientació: vertical (quatre files apilades, amb la tria de
     * treure'n o no les marques inicials de volum, tonalitat, tempo i
     * transposició) o apaisat (una sola pàgina sencera, sempre sense marques
     * ni barres de compàs, només amb línies de temps). Sense marques la
     * pàgina és paper pautat genèric, bo per a qualsevol tonalitat i
     * qualsevol tempo. Si es respon que no a la primera pregunta, no
     * s'imprimeix res (no hi hauria contingut a treure). Després pregunta
     * si el PDF s'ha d'<b>obrir</b> (es genera en un fitxer temporal i
     * s'obre amb el visor del sistema) o <b>desar</b> (selector de fitxer);
     * tancar el diàleg cancel·la.
     * <p>
     * [EN] Generates the score PDF. If the score is empty (neither notes nor
     * chords), it asks whether a blank dodecagram is wanted and, if so, its
     * orientation: portrait (four stacked rows, with the choice of dropping
     * or keeping the initial volume, key, tempo and transpose marks) or
     * landscape (one full page, always with no marks and no measure bars,
     * only beat lines). With no marks the page is generic staff paper, good
     * for any key and any tempo. Answering no to the first question prints
     * nothing (there would be no content to output). It then asks whether to
     * <b>open</b> the PDF (generated in a temporary file and shown with the
     * system viewer) or <b>save</b> it (file chooser); closing the dialog cancels.
     *
     * @param togg [CA] botó que ha llançat l'acció / [EN] button that triggered the action
     */
    public void onPrintButtonPressed(MyButton togg) {
        boolean blank = this.allPurposeScore.isBlankScore();
        boolean dropInitialMarks = false;
        boolean landscape = false;
        if (blank) {
            int resposta = MyDialogs.demanaConfirmacio(
                    I18n.t("print.blank.question"),
                    I18n.t("print.blank.title"));
            if (resposta != JOptionPane.YES_OPTION) {
                if (togg != null) togg.setPressed(false);
                return;
            }
            landscape = MyDialogs.demanaOrientacioBuit(
                    I18n.t("print.blank.orientation.question"),
                    I18n.t("print.blank.title"));
            if (!landscape) {
                dropInitialMarks = MyDialogs.demanaConfirmacio(
                        I18n.t("print.blank.dropMarks.question"),
                        I18n.t("print.blank.title")) == JOptionPane.YES_OPTION;
            }
        }
        int destI = MyDialogs.demanaObreOSalva(
                I18n.t("print.output.question"),
                I18n.t("print.output.title"));
        if (destI < 0) {
            if (togg != null) togg.setPressed(false);
            return;
        }
        boolean obre = (destI == 0);
        String defaultName = defaultFileName(".ddcgr.pdf");
        File file;
        if (obre) {
            // Obre: es genera en un fitxer temporal i s'obre amb el visor del sistema.
            try {
                String base = new File(defaultName).getName().replace(".pdf", "");
                if (base.length() < 3) base = base + "___";
                file = File.createTempFile(base + "_", ".pdf");
                file.deleteOnExit();
            } catch (java.io.IOException ex) {
                MyDialogs.mostraError(
                        I18n.f("print.error", ex.getMessage()),
                        I18n.t("MyController.dialog.error.title"));
                if (togg != null) togg.setPressed(false);
                return;
            }
        } else {
            String fitxer = MyDialogs.seleccionaFitxerEscriptura(null, defaultName, "pdf");
            if (fitxer == null || fitxer.isBlank()) {
                if (togg != null) togg.setPressed(false);
                return;
            }
            file = new File(fitxer);
            if (file.exists()) {
                int resposta = JOptionPane.showConfirmDialog(
                        null,
                        I18n.t("file.overwrite"),
                        I18n.t("MyController.dialog.confirm.title"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE);
                if (resposta == JOptionPane.NO_OPTION) {
                    if (togg != null) togg.setPressed(false);
                    return;
                }
            }
        }
        try {
            DodecagramPdfPrinter printer = new DodecagramPdfPrinter(this);
            if (landscape)   printer.printBlankLandscape(file);
            else if (blank)  printer.printBlank(file, dropInitialMarks);
            else             printer.print(file);
            if (obre) {
                if (java.awt.Desktop.isDesktopSupported()
                        && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.OPEN)) {
                    java.awt.Desktop.getDesktop().open(file);
                } else {
                    MyDialogs.mostraError(
                            I18n.t("print.output.openUnsupported"),
                            I18n.t("MyController.dialog.error.title"));
                }
            }
        } catch (Exception ex) {
            MyDialogs.mostraError(
                    I18n.f("print.error", ex.getMessage()),
                    I18n.t("MyController.dialog.error.title"));
            System.err.println("PDF error: " + ex.getMessage());
        }
        if (togg != null) togg.setPressed(false);
    }

    public void onPlayButtonPressed(MyButton togg) {
//        System.out.println("MyController::onPlayButtonPressed()");
        if (togg.isPressed()) {
            if (this.allPurposeScore.isGridColorsHaveChanged()){
                this.allPurposeScore.initOffscreen();
                this.myChordSymbolLine.initOffscreen();
                this.myLyrics.initOffscreen();
            }
            this.play();
        } else {
            this.pause();
//            this.cam.updateCurrentCol();
        }
    }

    public int getNextKey() {
        int oldMidi = this.allPurposeScore.getMidiKey();
        String name = ToneRange.getKeyName(oldMidi, this.allPurposeScore.getScaleMode());
        name = MyKeyCircles.next(name);
        int midi = ToneRange.getMidi(name);
        if (MyKeyCircles.isMajor(name)){
            this.allPurposeScore.setScaleMode('M');
        }
        else {
            this.allPurposeScore.setScaleMode('m');
        }
        return midi;
    }

    public int getPrevKey() {
        int oldMidi = this.allPurposeScore.getMidiKey();
        String name = ToneRange.getKeyName(oldMidi, this.allPurposeScore.getScaleMode());
        name = MyKeyCircles.prev(name);
        int midi = ToneRange.getMidi(name);
        if (MyKeyCircles.isMajor(name)){
            this.allPurposeScore.setScaleMode('M');
        }
        else {
            this.allPurposeScore.setScaleMode('m');
        }
        return midi;
    }

    public void onNextKeyButtonPressed(MyButton togg) {
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        int old_key = this.allPurposeScore.getMidiKey();
        int new_key = this.getNextKey();
        this.transpose(new_key - old_key);
        if (this.exercisesOn) {
            this.resetExercise();
        }
//        System.out.println("MyController::onNextKeyButtonPressed: (id) " + togg.getId() + " " + this.allPurposeScore.getMidiKey());
    }

    public void onPrevKeyButtonPressed(MyButton togg) {
        if (cam.isPlaying()) { togg.setPressed(false); return; }
//        System.out.println("MyController::onPrevKeyButtonPressed: (id) " + togg.getId());
        int old_key = this.allPurposeScore.getMidiKey();
        int new_key = this.getPrevKey();
        this.transpose(new_key - old_key);
        if (this.exercisesOn) {
            this.resetExercise();
        }
    }

    public void onResetKeyButtonPressed(MyButton togg) {
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        // Botó de tonalitat: demana la nova to i activa el workflow de canvi pendent.
        togg.setPressed(false);
        String to = MyDialogs.mostraInputDialog(I18n.t("keyButton.prompt"), I18n.t("keyButton.title"));
        if (to == null || to.isBlank()) return;
        char mode = ToneRange.getScaleMode(to);
        int newMidiKey = ToneRange.getMidiKey(to);
        if (mode == ' ' || newMidiKey < 0) {
            MyDialogs.mostraError(
                I18n.f("keyButton.invalidInput", to),
                I18n.t("MyController.dialog.error.title"));
            return;
        }
        int oldMidiKey = allPurposeScore.getMidiKey();
        int step = newMidiKey - oldMidiKey;
        MyGridScore.ScoreChange sc = new MyGridScore.ScoreChange();
        sc.midiKey   = newMidiKey;
        sc.scaleMode = mode;
        setPendingChange(sc, I18n.t("scoreChange.key"));
        pendingTransposeStep = step;
    }

    public void onNextExerciseButtonPressed(MyButton togg) {
        this.nextExercise();
    }

    public void onPrevExerciseButtonPressed(MyButton togg) {
        this.prevExercise();
    }

    public void onRestartExerciseButtonPressed(MyButton togg) {
        if (!"".equals(togg.getText())) {
            this.resetExercise();
        }
    }

    public void onPageNumButtonPressed(MyButton togg) {
        togg.setPressed(false);
        String input = (String) javax.swing.JOptionPane.showInputDialog(
                this.getUi(),
                I18n.t("goto.measure.prompt"),
                I18n.t("goto.measure.title"),
                javax.swing.JOptionPane.QUESTION_MESSAGE,
                null, null, null);
        if (input == null) return;
        try {
            int targetMeasure = Integer.parseInt(input.trim());
            int col = allPurposeScore.getFirstColOfMeasure(targetMeasure);
            if (col >= 0) {
                navigateToScoreCol(col);
                allPurposeScore.drawCurrentCamInOffscreen();
                getUi().getPanel().repinta(true);
            }
        } catch (NumberFormatException ex) {
            // entrada invàlida, ignorem
        }
    }

    public void onVolumeButtonPressed(MyButton togg) {
        if (cam.isPlaying()) return;
        this.buttons.hideTip();
        togg.setPressed(false);
        int currentVol = this.getMixer().getCurrentTrack().getVelocity();
        String input = MyDialogs.mostraInputDialog(
                I18n.t("MyController.onVolumeButtonPressed.prompt"),
                I18n.t("MyController.onVolumeButtonPressed.title"),
                String.valueOf(currentVol)
        );
        if (input == null) return;
        try {
            int requested = Integer.parseInt(input.trim());
            int clamped = Math.max(0, Math.min(127, requested));
            int trackId = this.getMixer().getCurrentTrackId();
            MyGridScore.ScoreChange sc = new MyGridScore.ScoreChange();
            sc.trackVelocities.put(trackId, clamped);
            setPendingChange(sc, I18n.t("scoreChange.volume"));
            // Després de setPendingChange: aquest neteja l'estat pendent anterior
            // i restauraria el volum que estem a punt de desar.
            this.pendingVolumeTrackId = trackId;
            this.pendingVolumePrevVelocity = currentVol;
            this.getMixer().getCurrentTrack().setVelocity(clamped);
            this.buttons.updateVolumeButton(volumeButtonText(clamped));
        } catch (NumberFormatException e) {
            MyDialogs.mostraError(
                    I18n.f("MyController.onVolumeButtonPressed.invalidInput", input),
                    I18n.t("MyController.dialog.error.title")
            );
        }
    }

    public void onFirstPageButtonPressed(MyButton togg) {
        this.stop();
        this.cam.reset();
        // Des del principi es torna a la primera volta.
        if (this.myLyrics.getEstrofa() > 1 && getRepeatPlan() != null) this.myLyrics.setEstrofa(1);
        this.buttons.stopPlayButton();
//        this.drawFull(true);
    }

    public void onScreenResizedQuick() {
        if (allPurposeScore == null) return;
        repositionAllComponents();
        setNeedsDrawing(true);
    }

    private void repositionAllComponents() {
        if (allPurposeScore == null) return;
        boolean left = !allPurposeScore.isUseScreenKeyboardRight();
        screen.setDimensions(0, 0, (int) Settings.getnColsScreen(), (int) Settings.getnRowsScreen());
        keyboard.setDimensions(Settings.getKeyboardFirstCol(left), Settings.getKeyboardFirstRow(),
                               Settings.getnColsKeyboard(), Settings.getnRowsKeyboard());
        cam.setDimensions(Settings.getCamFirstCol(left), Settings.getCamFirstRow(),
                          Settings.getnColsCam(), Settings.getnRowsCam());
        allPurposeScore.setDimensions(Settings.getScoreFirstCol() + allPurposeScore.getDelay(left),
                                      Settings.getScoreFirstRow(), Settings.getnColsScore(), Settings.getnRowsScore());
        statusLine.setDimensions(Settings.getStatusFirstCol(), Settings.getStatusFirstRow(),
                                 Settings.getnColsStatus(), Settings.getnRowsStatus());
        myChordSymbolLine.setDimensions(Settings.getChordFirstCol(), Settings.getChordFirstRow(),
                                        Settings.getnColsChord(), Settings.getnRowsChord());
        myLyrics.setDimensions(Settings.getLyricsFirstCol(), Settings.getLyricsFirstRow(),
                               Settings.getnColsLyrics(), Settings.getnRowsLyrics());
        buttons.resetButtons(Settings.getFirstColControl(), Settings.getControlFirstRow(),
                             Settings.getnColsControl(), Settings.getnRowsControl());
    }

    public void onScreenResized() {
        if (allPurposeScore == null) {
            setNeedsDrawing(true);
            return;
        }
        repositionAllComponents();
        allPurposeScore.initOffscreen();
        myChordSymbolLine.initOffscreen();
        myLyrics.initOffscreen();
        allPurposeScore.drawFullGridinOffscreen();
        myChordSymbolLine.drawFullChordLineInOffscreen();
        myLyrics.drawFullLyricsInOffscreen();
        setNeedsDrawing(true);
        if (getUi() != null && getUi().getPanel() != null) {
            getUi().getPanel().repinta(true);
        }
    }

    public void drawFull(boolean full){
        this.setNeedsDrawing(true);
        //this.allPurposeScore.setDrawNewCol(!full);
        //this.allPurposeScore.setRedrawFullGrid(full);
        //if (this.getUi().getPanel()!=null) this.getUi().getPanel().repinta(true);
    }
    
    public void onNextPageButtonPressed(MyButton togg) {
        this.stop();
        // Amplia el buffer abans de passar pàgina: nextPage() es nega a avançar
        // més enllà de nColsBuffer, i abans el buffer només creixia en escriure
        // notes, de manera que no es podia navegar més enllà del contingut.
        expandBufferIfNeeded(allPurposeScore.getCurrentCol()
                + allPurposeScore.getFixedColsPerPage());
        this.cam.nextPage();
        this.buttons.stopPlayButton();
        this.updateTextOfButtons();
        this.drawFull(true);
    }

    public void onPrevPageButtonPressed(MyButton togg) {
        this.stop();
        this.cam.prevPage();
        this.buttons.stopPlayButton();
        this.updateTextOfButtons();
        this.drawFull(true);
    }

    public void onPrevColButtonPressed(MyButton togg) {
        if (allPurposeScore.getCurrentCol() < allPurposeScore.getNColsBuffer()) {
            allPurposeScore.setCurrentCol(allPurposeScore.getCurrentCol() + 1);
            updateTextOfButtons();
        }
        if (replicador != null && replicador.isAlive()) {
            return;
        }

        // Crear un fil per avançar passos mentre el botó està premut
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    // Pausa entre cada pas per controlar la velocitat
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS); // Ajusta el temps segons sigui necessari
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    if (allPurposeScore.getCurrentCol() < allPurposeScore.getNColsBuffer()) {
                        allPurposeScore.setCurrentCol(allPurposeScore.getCurrentCol() + 1);
                        updateTextOfButtons();
                        allPurposeScore.drawCurrentCamInOffscreen();
                        this.getUi().getPanel().repinta(true);
                    }
                    // Pausa entre cada pas per controlar la velocitat
                    Thread.sleep(25); // Ajusta el temps segons sigui necessari
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        replicador.start();
    }

    public void onNextColButtonPressed(MyButton togg) {
//        System.out.println("MyController:onNextCol() currentCol = "+this.allPurposeScore.getCurrentCol());
        boolean left = !this.getAllPurposeScore().isUseScreenKeyboardRight();
        if (allPurposeScore.getCurrentCol() > (Settings.getInitialCurrentCol(left,allPurposeScore))) {
            allPurposeScore.setCurrentCol(allPurposeScore.getCurrentCol() - 1);
            updateTextOfButtons();
        }
        if (replicador != null && replicador.isAlive()) {
            return;
        }

        // Crear un fil per avançar passos mentre el botó està premut
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    // Pausa entre cada pas per controlar la velocitat
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS); // Ajusta el temps segons sigui necessari
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    if (allPurposeScore.getCurrentCol() >(Settings.getInitialCurrentCol(left,allPurposeScore))) {
                        allPurposeScore.setCurrentCol(allPurposeScore.getCurrentCol() - 1);
                        updateTextOfButtons();
                        allPurposeScore.drawCurrentCamInOffscreen();
                        this.getUi().getPanel().repinta(true);
                    }
                    // Pausa entre cada pas per controlar la velocitat
                    Thread.sleep(25); // Ajusta el temps segons sigui necessari
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        replicador.start();
    }

    public void onTempoButtonPressed(MyButton togg) {
        if (cam.isPlaying()) return;
        this.buttons.hideTip();
        togg.setPressed(false);
        String input = MyDialogs.mostraInputDialog(
                I18n.t("MyController.onTempoButtonPressed.prompt"),
                I18n.t("MyController.onTempoButtonPressed.title"),
                String.valueOf(MyTempo.getPlaybackTempo())
        );
        if (input == null) {
            return;
        }
        try {
            int requested = Integer.parseInt(input);
            // Clamp the value without touching MyTempo state (preserves playbackTempo).
            int clamped = Math.max(0, Math.min(Settings.MAX_BPM, requested));
            MyGridScore.ScoreChange sc = new MyGridScore.ScoreChange();
            sc.tempo = clamped;
            setPendingChange(sc, I18n.t("scoreChange.tempo"));
        } catch (NumberFormatException e) {
            MyDialogs.mostraError(
                    I18n.f("MyController.onTempoButtonPressed.invalidInput", input),
                    I18n.t("MyController.dialog.error.title")
            );
        }
    }
    
    /** Pas dels botons Spd+/Spd- sobre la marca de tempo vigent, en BPM. */
    private static final int TEMPO_MARK_STEP = 5;
    /** Pas dels botons Vol+/Vol- sobre la marca de volum vigent. */
    private static final int VOLUME_MARK_STEP = 10;

    /** Columna de la marca de tempo vigent a {@code col}; 0 si no n'hi ha cap. */
    private int tempoMarkColAt(int col) {
        for (java.util.Map.Entry<Integer, MyGridScore.ScoreChange> en
                : allPurposeScore.getChangeMap().headMap(Math.max(0, col), true).descendingMap().entrySet()) {
            if (en.getValue().tempo != null) return en.getKey();
        }
        return 0;
    }

    /** Columna de la marca de volum vigent per a {@code trackId}; 0 si no n'hi ha cap. */
    private int volumeMarkColAt(int col, int trackId) {
        for (java.util.Map.Entry<Integer, MyGridScore.ScoreChange> en
                : allPurposeScore.getChangeMap().headMap(Math.max(0, col), true).descendingMap().entrySet()) {
            if (en.getValue().trackVelocities.containsKey(trackId)) return en.getKey();
        }
        return 0;
    }

    /**
     * [CA] Modifica la marca de tempo vigent a la posició d'edició (o la de la
     * columna 0 si no n'hi ha cap) sumant-hi {@code delta} BPM. Spd+/Spd- editen
     * la partitura: el valor queda desat i el botó mostra sempre el de la marca.
     * <p>
     * [EN] Changes the tempo mark in force at the editing position (or the one at
     * column 0 if there is none) by {@code delta} BPM. Spd+/Spd- edit the score:
     * the value is persisted and the button always shows the mark's value.
     *
     * @param delta [CA] BPM a sumar (pot ser negatiu) / [EN] BPM to add (may be negative)
     */
    private void adjustTempoMark(int delta) {
        int editCol = getEditingCol();
        int markCol = tempoMarkColAt(editCol);
        MyGridScore.ScoreChange eff = allPurposeScore.getEffectiveChange(editCol);
        int cur  = (eff.tempo != null) ? eff.tempo : Settings.DEFAULT_TEMPO;
        int next = Math.max(0, Math.min(Settings.MAX_BPM, cur + delta));
        if (next == cur) return;
        beginMarkGesture(markCol);
        MyGridScore.ScoreChange entry = markEntryAt(markCol);
        entry.tempo = next;
        allPurposeScore.putScoreChange(markCol, entry);
        MyTempo.setTempo(next);
        needsSaving = true;
        redrawChordLine();
        updateTextOfButtons();
    }

    /**
     * [CA] Com {@link #adjustTempoMark(int)} però per al volum del track actual.
     * <p>
     * [EN] Like {@link #adjustTempoMark(int)} but for the current track volume.
     *
     * @param delta [CA] unitats de velocity a sumar / [EN] velocity units to add
     */
    private void adjustVolumeMark(int delta) {
        MyTrack track = this.getMixer().getCurrentTrack();
        if (track == null) return;
        int trackId = this.getMixer().getCurrentTrackId();
        int editCol = getEditingCol();
        int markCol = volumeMarkColAt(editCol, trackId);
        MyGridScore.ScoreChange eff = allPurposeScore.getEffectiveChange(editCol);
        Integer effVel = eff.trackVelocities.get(trackId);
        int cur  = (effVel != null) ? effVel : track.getVelocity();
        int next = Math.max(0, Math.min(127, cur + delta));
        if (next == cur) return;
        beginMarkGesture(markCol);
        MyGridScore.ScoreChange entry = markEntryAt(markCol);
        entry.trackVelocities.put(trackId, next);
        allPurposeScore.putScoreChange(markCol, entry);
        track.setVelocity(next);
        this.mixer.refreshMixer();
        needsSaving = true;
        redrawChordLine();
        updateTextOfButtons();
    }

    /**
     * [CA] Obre un gest d'edició de marca amb Spd+/-/Vol+/-: desa l'entrada
     * anterior perquè mantenir el botó premut generi un sol pas d'undo, no un
     * per cada increment. Es tanca a {@link #commitMarkGesture()}.
     * <p>
     * [EN] Opens a mark-editing gesture with Spd+/-/Vol+/-: stores the previous
     * entry so that holding the button down produces a single undo step instead
     * of one per increment. Closed by {@link #commitMarkGesture()}.
     *
     * @param col [CA] columna de la marca editada / [EN] column of the edited mark
     */
    private void beginMarkGesture(int col) {
        if (gestureMarkCol != -1) return;
        gestureMarkCol = col;
        MyGridScore.ScoreChange old = allPurposeScore.getChangeMap().get(col);
        gestureOldEntry = (old == null) ? null : old.copy();
    }

    /**
     * [CA] Tanca el gest obert per {@link #beginMarkGesture(int)} i registra un
     * únic event d'undo si l'entrada ha canviat. Cridat en deixar anar el botó.
     * <p>
     * [EN] Closes the gesture opened by {@link #beginMarkGesture(int)} and
     * records a single undo event if the entry changed. Called on button release.
     */
    private void commitMarkGesture() {
        if (gestureMarkCol == -1) return;
        int col = gestureMarkCol;
        MyGridScore.ScoreChange old = gestureOldEntry;
        gestureMarkCol  = -1;
        gestureOldEntry = null;
        MyGridScore.ScoreChange now = allPurposeScore.getChangeMap().get(col);
        now = (now == null) ? null : now.copy();
        boolean changed = (old == null) ? (now != null) : !old.sameAs(now);
        if (changed) {
            afegirEvent(new ScoreChangeEvent(this, col, old, now));
        }
    }

    public void onFasterButtonPressed(MyButton togg) {
        // Spd+: edita la marca de tempo vigent (queda desada a la partitura).
        // El botó mostra sempre el valor de la marca.
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        adjustTempoMark(TEMPO_MARK_STEP);
        if (replicador != null && replicador.isAlive()) {
            return;
        }
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    // Redibuix a l'EDT: fer-ho des d'aquest fil reescrivia
                    // l'offscreen mentre l'EDT el copiava a pantalla.
                    javax.swing.SwingUtilities.invokeAndWait(() -> {
                        if (!togg.isPressed()) return;
                        adjustTempoMark(TEMPO_MARK_STEP);
                    });
                    Thread.sleep(Settings.BUTTON_REPEAT_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    e.printStackTrace();
                }
            }
        });
        replicador.start();
    }

    public void onLouderButtonPressed(MyButton togg) {
        // Vol+: edita la marca de volum vigent del track actual.
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        adjustVolumeMark(VOLUME_MARK_STEP);
        if (replicador != null && replicador.isAlive()) {
            return;
        }
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    // Redibuix a l'EDT: fer-ho des d'aquest fil reescrivia
                    // l'offscreen mentre l'EDT el copiava a pantalla.
                    javax.swing.SwingUtilities.invokeAndWait(() -> {
                        if (!togg.isPressed()) return;
                        adjustVolumeMark(VOLUME_MARK_STEP);
                    });
                    Thread.sleep(Settings.BUTTON_REPEAT_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    e.printStackTrace();
                }
            }
        });
        replicador.start();
    }

    public void onQuieterButtonPressed(MyButton togg) {
        // Vol-: edita la marca de volum vigent del track actual.
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        adjustVolumeMark(-VOLUME_MARK_STEP);
        if (replicador != null && replicador.isAlive()) {
            return;
        }
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    // Redibuix a l'EDT: fer-ho des d'aquest fil reescrivia
                    // l'offscreen mentre l'EDT el copiava a pantalla.
                    javax.swing.SwingUtilities.invokeAndWait(() -> {
                        if (!togg.isPressed()) return;
                        adjustVolumeMark(-VOLUME_MARK_STEP);
                    });
                    Thread.sleep(Settings.BUTTON_REPEAT_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    e.printStackTrace();
                }
            }
        });
        replicador.start();
    }

    public void onSlowerButtonPressed(MyButton togg) {
        // Spd-: edita la marca de tempo vigent (queda desada a la partitura).
        // El botó mostra sempre el valor de la marca.
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        adjustTempoMark(-TEMPO_MARK_STEP);
        if (replicador != null && replicador.isAlive()) {
            return;
        }
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    // Redibuix a l'EDT: fer-ho des d'aquest fil reescrivia
                    // l'offscreen mentre l'EDT el copiava a pantalla.
                    javax.swing.SwingUtilities.invokeAndWait(() -> {
                        if (!togg.isPressed()) return;
                        adjustTempoMark(-TEMPO_MARK_STEP);
                    });
                    Thread.sleep(Settings.BUTTON_REPEAT_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    e.printStackTrace();
                }
            }
        });
        replicador.start();
    }

    public void onTitleButtonPressed(MyButton togg) {
        String title = this.allPurposeScore.getTitle();
        title = MyDialogs.mostraInputDialog(I18n.t("MyController.score.title.prompt"), I18n.t("MyController.score.title.label"), title);
        if (title != null) {
            this.allPurposeScore.setTitle(title);
        }
        togg.setPressed(false);
        updateWindowTitle();
        this.statusLine.setText(scoreStatusText());
    }

    public void onAuthorButtonPressed(MyButton togg) {
        String author = this.allPurposeScore.getAuthor();
        author = MyDialogs.mostraInputDialogAllowEmpty(I18n.t("MyController.score.author.prompt"), I18n.t("MyController.score.author.label"), author);
        if (author != null) {
            this.allPurposeScore.setAuthor(author);
        }
        togg.setPressed(false);
        updateWindowTitle();
        this.statusLine.setText(scoreStatusText());
    }

    public void onDescriptionButtonPressed(MyButton togg) {
        String descr = this.allPurposeScore.getDescription();
        descr = MyDialogs.mostraInputDialogAllowEmpty(I18n.t("MyController.score.description.prompt"), I18n.t("MyController.score.description.label"), descr);
        if (descr != null) {
            this.allPurposeScore.setDescription(descr);
        }
        togg.setPressed(false);
        this.statusLine.setText(scoreStatusText());
    }

    public void onTransposeDownButtonPressed(MyButton togg) {
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        this.transpose(-1);
        if (replicador != null && replicador.isAlive()) {
            return;
        }
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    // Transposició i redibuix han d'anar a l'EDT. Fets des
                    // d'aquest fil, l'offscreen es reescrivia mentre l'EDT el
                    // copiava a pantalla i s'hi veia la franja en blanc del
                    // buffer a mig esborrar. invokeAndWait, a més, garanteix
                    // que la pausa següent compti a partir del pas ja pintat.
                    javax.swing.SwingUtilities.invokeAndWait(() -> {
                        if (!togg.isPressed()) return;
                        this.transpose(-1);
                        allPurposeScore.drawCurrentCamInOffscreen();
                        this.getUi().getPanel().repinta(true);
                    });
                    // Mateixa cadència que la resta de botons de pas de valor
                    // (Faster/Slower/Louder/Quieter). Amb 25 ms la repetició
                    // saltava 2-3 semitons en una premuda curta.
                    Thread.sleep(Settings.BUTTON_REPEAT_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    e.printStackTrace();
                }
            }
        });
        replicador.start();
    }

    /**
     * [CA] El botó de repeticions: obre la finestra de marques, amb el detector.
     * [EN] The repeats button: opens the marks window, detector included.
     *
     * @param togg [CA] el botó / [EN] the button
     */
    public void onRepeatButtonPressed(MyButton togg) {
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        this.buttons.hideTip();
        RepeatMenu.marques(this);
        togg.setPressed(false);
    }

    /** [CA] Deixa una marca de repetició a punt de col·locar. / [EN] Arms a repeat mark for placing. */
    void startRepeatMark(String marca) {
        MyGridScore.ScoreChange sc = new MyGridScore.ScoreChange();
        sc.repeats.add(marca);
        setPendingChange(sc, RepeatMenu.nom(marca));
    }

    /** [CA] Deixa el títol d'una part a punt de col·locar. / [EN] Arms a section title for placing. */
    void startPart(String titol) {
        MyGridScore.ScoreChange sc = new MyGridScore.ScoreChange();
        sc.part = titol;
        setPendingChange(sc, I18n.f("part.mark.info", RepeatMenu.html(titol)));
    }

    /**
     * [CA] On va una marca de repetició clicada a {@code col}: a la barra de compàs més
     * propera o, si {@code exacte}, al temps més proper (per a repeticions amb
     * anacrusi). Les que tanquen un compàs no poden anar a la columna 0.
     * [EN] Where a repeat mark goes: the nearest barline, or the nearest beat.
     */
    private int snapRepeatMark(int col, String marca, boolean exacte) {
        int n = allPurposeScore.getNumCols();
        boolean[] temps = new boolean[n + 1], barra = new boolean[n + 1];
        allPurposeScore.computeBeatMeasureLines(n + 1, temps, barra);
        int millor = -1;
        for (int c = RepeatMarks.isCloser(marca) ? 1 : 0; c <= n; c++) {
            if (!barra[c] && !(exacte && temps[c])) continue;
            if (millor < 0 || Math.abs(c - col) < Math.abs(millor - col)) millor = c;
            else break;
        }
        return Math.max(0, millor);
    }

    /** [CA] La barra on acaba la música. / [EN] The barline where the music ends. */
    private int endBarline() {
        int fi = Math.max(1, allPurposeScore.contentRange()[1]);
        int n = allPurposeScore.getNumCols();
        boolean[] barra = new boolean[n + 1];
        allPurposeScore.computeBeatMeasureLines(n + 1, null, barra);
        while (fi < n && !barra[fi]) fi++;
        return fi;
    }

    /**
     * [CA] Posa al dia la pantalla quan el plec de repeticions (o desfer-lo) ha canviat
     * tota la partitura. Torna a la primera pàgina.
     * [EN] Refreshes everything after folding the score or undoing it.
     */
    public void refreshAfterFold() {
        clearMarkSelection();
        selectionActive = false;
        cam.reset();
        myLyrics.setEstrofa(1);
        myLyrics.setNeedsDrawing(true);
        allPurposeScore.updateStopMarker();
        allPurposeScore.refreshTrackNoteCounts();
        refreshAfterChangeMapEdit(0);
    }

    public void onTransposeUpButtonPressed(MyButton togg) {
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        this.transpose(1);
        if (replicador != null && replicador.isAlive()) {
            return;
        }
        replicador = new Thread(() -> {
            if (togg.isPressed()) {
                try {
                    Thread.sleep(Settings.BUTTON_REPEAT_INITIAL_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            while (togg.isPressed()) {
                try {
                    // Transposició i redibuix han d'anar a l'EDT. Fets des
                    // d'aquest fil, l'offscreen es reescrivia mentre l'EDT el
                    // copiava a pantalla i s'hi veia la franja en blanc del
                    // buffer a mig esborrar. invokeAndWait, a més, garanteix
                    // que la pausa següent compti a partir del pas ja pintat.
                    javax.swing.SwingUtilities.invokeAndWait(() -> {
                        if (!togg.isPressed()) return;
                        this.transpose(1);
                        allPurposeScore.drawCurrentCamInOffscreen();
                        this.getUi().getPanel().repinta(true);
                    });
                    // Mateixa cadència que la resta de botons de pas de valor
                    // (Faster/Slower/Louder/Quieter). Amb 25 ms la repetició
                    // saltava 2-3 semitons en una premuda curta.
                    Thread.sleep(Settings.BUTTON_REPEAT_INTERVAL_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    e.printStackTrace();
                }
            }
        });
        replicador.start();
    }

    public void onSaveButtonPressed(MyButton togg) {
        this.buttons.hideTip();
        togg.setPressed(false);
        this.saveScore("");
    }

    public void onLoadButtonPressed(MyButton togg) {
        this.buttons.hideTip();
        togg.setPressed(false);
        this.updateTextOfButtons();
        MyNewPanel panel = getUi() != null ? getUi().getPanel() : null;
        if (panel != null) {
            MyNewPanel.setRepintaWasCalled(true);
            panel.paintImmediately(0, 0, panel.getWidth(), panel.getHeight());
        }
        this.loadScore("");
        togg.setPressed(false);
    }

    /** Mostra un diàleg no modal que demana a l'usuari que cliqui la nota arrel al teclat. */
    private void showSelectingDialog() {
        if (selectingDialog != null) selectingDialog.dispose();
        javax.swing.JDialog dlg = new javax.swing.JDialog(
                this.getUi(), I18n.t("choice.selectingDialog.title"), false);
        dlg.setDefaultCloseOperation(javax.swing.JDialog.DO_NOTHING_ON_CLOSE);
        javax.swing.JLabel label = new javax.swing.JLabel(
                I18n.t("buttonLayout.SelectChoiceButton.selectingTip"),
                javax.swing.SwingConstants.CENTER);
        label.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 24, 8, 24));
        javax.swing.JButton btnCancel = new javax.swing.JButton(I18n.t("choice.selectingDialog.cancel"));
        btnCancel.addActionListener(ev -> {
            deactivateSelectingMode();
            if (selectingDialog != null) { selectingDialog.dispose(); selectingDialog = null; }
            allPurposeScore.drawCurrentCamInOffscreen();
            getUi().getPanel().repinta(true);
        });
        javax.swing.JPanel contentPanel = new javax.swing.JPanel(new java.awt.BorderLayout(0, 8));
        contentPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 24, 16, 24));
        contentPanel.add(label, java.awt.BorderLayout.CENTER);
        contentPanel.add(btnCancel, java.awt.BorderLayout.SOUTH);
        dlg.add(contentPanel);
        dlg.pack();
        dlg.setLocationRelativeTo(this.getUi());
        dlg.setVisible(true);
        selectingDialog = dlg;
    }

    /** Tanca el diàleg de selecció d'arrel si estava obert. */
    private void closeSelectingDialog() {
        if (selectingDialog != null) {
            selectingDialog.dispose();
            selectingDialog = null;
        }
    }

    public void deactivateSelectingMode() {
        MyChoice choice = this.allPurposeScore.getChoice();
        choice.setSelecting(false);
        MyButton btn = this.buttons.getSelectChoiceButton();
        if (btn != null) btn.setPressed(false);
        this.allPurposeScore.setGridColorsHaveChanged(true);
        closeSelectingDialog();
    }

    public void onSelectChoiceButtonPressed(MyButton togg) {
        MyChoice choice = this.allPurposeScore.getChoice();
        if (choice.isSelecting()) {
            deactivateSelectingMode();
        } else {
            boolean done = choice.showChoiceDialog();
            if (!done) {
                choice.setSelecting(true);
                togg.setPressed(true);
                showSelectingDialog();
            } else {
                togg.setPressed(false);
                this.allPurposeScore.drawCurrentCamInOffscreen();
                this.getUi().getPanel().repinta(true);
            }
        }
    }

    public void onNewButtonPressed(MyButton togg) {
        if (ToneRange.isModeOverridden()) {
            // Mode temporal (piano): Nova torna a la configuració del config.properties.
            dodecagraphone.ui.MyMain.reiniciaInterficie(ToneRange.getConfiguredMetallophone(),
                    c -> c.newScore());
            return;
        }
        this.newScore();
    }

//    public void onTrackButtonPressed(MyButton togg) {
//        this.changeCurrentTrack();
//    }
//
//    public void onChannelButtonPressed(MyButton togg) {
//        this.changeCurrentChannelOfCurrentTrack();
//    }
//
    public void onInstrButtonPressed(MyButton togg) {
        this.changeInstrOfCurrentTrack();
    }

    public void onMixerButtonPressed(MyButton togg) {
        if (togg.isPressed()) {
            this.mixer.showMixer();
        } else {
            this.mixer.closeMixerWindow();
        }
    }

    public void onFitAnacrusisButtonPressed(MyButton togg) {
        if (togg.isPressed()) {
            detectAnacrusis();
        }
        Settings.setFitAnacrusis(togg.isPressed());
        this.allPurposeScore.setFitAnacrusisScore(togg.isPressed());
        this.allPurposeScore.drawFullGridinOffscreen();
        this.myChordSymbolLine.drawFullChordLineInOffscreen();
        this.myLyrics.setNeedsDrawing(true);
        this.myLyrics.drawFullLyricsInOffscreen();
        this.drawFull(true);
    }

    public void onMetronomeButtonPressed(MyButton togg) {
        Settings.setMetronome(togg.isPressed());
    }

    public void onTremoloButtonPressed(MyButton togg) {
        if (togg.isPressed()) {
            activateTremolo();
        } else {
            deactivateTremolo();
        }
        this.allPurposeScore.drawFullGridinOffscreen();
        this.drawFull(true);
    }

    private void activateTremolo() {
        tremoloActive = true;
        int ch = this.mixer.getCurrentChannelOfCurrentTrack();
        int tr = this.mixer.getCurrentTrackId();
        int nKeys = this.allPurposeScore.getnKeys();
        int nCols = this.allPurposeScore.getLastColWritten();
        for (int col = 0; col < nCols; col++) {
            for (int row = 0; row < nKeys; row++) {
                MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                if (sq == null) continue;
                final int fCh = ch, fTr = tr;
                java.util.Optional<MyGridSquare.SubSquare> noteOpt = sq.getPoliNotes().stream()
                    .filter(n -> n.getChannel() == fCh && n.getTrack() == fTr)
                    .findFirst();
                if (!noteOpt.isPresent()) continue;
                MyGridSquare.SubSquare note = noteOpt.get();
                // Assignem isFirstSquareOfNote EXPLÍCITAMENT segons l'estat real is_linked:
                // addNoteAtCell sempre crea amb is_linked=false; linkNoteAtCell linka després
                // sense tocar isFirstSquareOfNote, de manera que el constructor no és suficient.
                if (note.isLinked()) {
                    note.setFirstSquareOfNote(false); // continuació: marcar com a no-primera
                    sq.unlinkNote(ch, tr, 0, true, false, false, false);
                } else {
                    note.setFirstSquareOfNote(true); // inici de nota o nota aïllada
                }
            }
        }
    }

    private void deactivateTremolo() {
        tremoloActive = false;
        int ch = this.mixer.getCurrentChannelOfCurrentTrack();
        int tr = this.mixer.getCurrentTrackId();
        int nKeys = this.allPurposeScore.getnKeys();
        int nCols = this.allPurposeScore.getLastColWritten();
        for (int col = 0; col < nCols; col++) {
            for (int row = 0; row < nKeys; row++) {
                MyGridSquare sq = this.allPurposeScore.getGridSquare(row, col);
                if (sq == null) continue;
                final int fCh = ch, fTr = tr;
                java.util.Optional<MyGridSquare.SubSquare> noteOpt = sq.getPoliNotes().stream()
                    .filter(n -> n.getChannel() == fCh && n.getTrack() == fTr)
                    .findFirst();
                if (!noteOpt.isPresent()) continue;
                MyGridSquare.SubSquare note = noteOpt.get();
                // Re-linka si és continuació (isFirstSquareOfNote=false, fixat al constructor)
                // Cobreix tant notes originals com notes noves afegides per drag durant el tremolo
                if (!note.isFirstSquareOfNote() && col > 0) {
                    MyGridSquare prev = this.allPurposeScore.getGridSquare(row, col - 1);
                    if (prev != null && prev.getPoliNotes().stream()
                            .anyMatch(n -> n.getChannel() == fCh && n.getTrack() == fTr)) {
                        sq.linkNote(ch, tr, 0, true, false, false, false);
                    }
                }
            }
        }
    }

    public boolean isTremoloActive() {
        return tremoloActive;
    }

    private void resetTremolo() {
        tremoloActive = false;
    }

    /** Detecta anacrusa i actualitza el botó de compàs si el resultat ha canviat. */
    private void refreshAnacrusis() {
        boolean before = Settings.isHasAnacrusis();
        detectAnacrusis();
        if (Settings.isHasAnacrusis() != before) {
            int[] mb = allPurposeScore.getMeasureAndBeatAt(getEditingCol());
            this.buttons.updatePageNumButton(mb[0] + " (" + mb[1] + ")");
        }
    }

    public void detectAnacrusis() {
        if (this.allPurposeScore.getLastColWritten() == 0) {
            Settings.setHasAnacrusis(false);
            return;
        }
        int beatCols = Settings.getnColsBeat();
        int nKeys = this.allPurposeScore.getnKeys();
        java.util.List<dodecagraphone.model.component.MyGridSquare.SubSquare> firstBeat =
            this.allPurposeScore.getNotesOfRegion(0, 0, nKeys - 1, beatCols - 1);
        Settings.setHasAnacrusis(firstBeat.isEmpty());
    }

    private MeterData inputMeterDialog(MeterData defaultValue) {
        Component parentComponent = this.getUi();
        int currentNMeasuresCam = Settings.getnMeasuresCam();
        return MeterDialog.show(
                parentComponent,
                defaultValue.meterType,
                defaultValue.meterPattern,
                "",
                currentNMeasuresCam
        );
    }

    public void onTimeSignatureButtonPressed(MyButton togg) {
        if (cam.isPlaying()) { togg.setPressed(false); return; }
        String currentTS = this.allPurposeScore.params2TimeSignature();
        MeterData current = MeterDialog.timeSignature2MeterData(currentTS);
        MeterData selection = inputMeterDialog(current);
        if (selection == null) {
            togg.setPressed(false);
            return;
        }
        String compas = MeterDialog.meterData2TimeSignature(selection);
        // Analitza el nou compàs SEN aplicar-lo globalment:
        // guardem els valors actuals, parsem els nous, i restaurem els antics.
        int oldNBeatsMeasure = allPurposeScore.getNumBeatsMeasure();
        int oldBeatFigure    = allPurposeScore.getBeatFigure();
        int oldNColsQuarter  = Settings.getnColsQuarter();
        this.allPurposeScore.timeSignature2Params(compas); // aplica temporalment
        int newNBeatsMeasure = allPurposeScore.getNumBeatsMeasure();
        int newBeatFigure    = allPurposeScore.getBeatFigure();
        int newNColsQuarter  = Settings.getnColsQuarter();
        int newNColsBeat     = Settings.getnColsBeat();
        // Restaura els valors antics (el canvi s'aplicarà a la columna triada)
        allPurposeScore.setNumBeatsMeasure(oldNBeatsMeasure);
        allPurposeScore.setBeatFigure(oldBeatFigure);
        Settings.setnColsQuarter(oldNColsQuarter);
        Settings.updateNColsBeat();
        MetaMessage message = MyMidiScore.composeTimeSignatureMessage(compas);
        this.allPurposeScore.placeAppendMidiMessage(message);
        // Crea el canvi pendent (s'aplicarà a la columna on l'usuari faci clic)
        MyGridScore.ScoreChange sc = new MyGridScore.ScoreChange();
        sc.nBeatsMeasure = newNBeatsMeasure;
        sc.beatFigure    = newBeatFigure;
        sc.nColsQuarter  = newNColsQuarter;
        sc.nColsBeat     = newNColsBeat;
        sc.nMeasuresCam  = selection.nMeasuresCam;
        // NO canviem Settings.nMeasuresCam aquí: ho farà applyChangesAt quan el canvi
        // es col·loqui. Canviar-lo ara desincronitzaria getColWidth() de cam.nCols.
        setPendingChange(sc, I18n.t("scoreChange.timeSignature"));
        togg.setPressed(false);
    }

    public void changeCurrentTrack() {
        // this.mixer.changeCurrentTrack();
        throw new IllegalStateException("changeCurrentTrack not implemented");
    }

    public void changeInstrOfCurrentTrack() {
        this.getButtons().onButtonRelesased(this.getButtons().getId_InstrButton());
        int chan = this.mixer.getCurrentChannelOfCurrentTrack();
        String opcio = MyDialogs.showDialog(this.getUi(), I18n.f("MyController.instr.change.prompt", chan), I18n.t("MyController.instr.change.title"), SoundWithMidi.getInstrumentsStringList());
        if (opcio != null && !opcio.isEmpty()) {
            opcio = opcio.trim();
            String[] parts = opcio.split(" ");
            int newInstr = Integer.parseInt(parts[0]);
            MyTrack trk = this.mixer.getCurrentTrack();
            if (chan != 9 && trk != null && !cam.isPlaying()) {
                // El canvi d'instrument és una marca: es demana la columna, com amb el volum.
                // No s'aplica fins que es col·loca (applyChangesAt la segueix per la partitura).
                MyGridScore.ScoreChange sc = new MyGridScore.ScoreChange();
                sc.trackInstruments.put(this.mixer.getCurrentTrackId(), newInstr);
                setPendingChange(sc, I18n.t("scoreChange.instrument"));
                this.mixer.refreshMixer();
                this.updateTextOfButtons();
                return;
            }
            SoundWithMidi.assignInstToChannel(chan, newInstr);
            SoundWithMidi.runProgramChange(chan, newInstr);
            MyTrack currentTrack = this.mixer.getCurrentTrack();
            if (currentTrack != null) {
                int offset = InstrumentRange.calcDisplayOffset(newInstr, ToneRange.getLowestMidi(), ToneRange.getHighestMidi());
                currentTrack.setDisplayOffset(offset);
            }
        }
        this.mixer.refreshMixer();
        this.updateTextOfButtons();
    }

    public void changeCurrentChannelOfCurrentTrack() {
        // this.mixer.changeCurrentChannelOfCurrentTrack();
        throw new IllegalStateException("changeCurrentChannelOfCurrentTrack not implemented");
    }

    private void updateWindowTitle() {
        String base = this.getUi().getVersion();
        String title  = this.allPurposeScore != null ? this.allPurposeScore.getTitle()  : "";
        String author = this.allPurposeScore != null ? this.allPurposeScore.getAuthor() : "";
        boolean hasTitle  = title  != null && !title.trim().isEmpty();
        boolean hasAuthor = author != null && !author.trim().isEmpty();
        String suffix = "";
        if (hasTitle && hasAuthor) suffix = " — " + title + " (" + author + ")";
        else if (hasTitle)         suffix = " — " + title;
        else if (hasAuthor)        suffix = " — (" + author + ")";
        this.getUi().setTitle(base + suffix);
    }

    private String scoreStatusText() {
        String title  = allPurposeScore.getTitle();
        String author = allPurposeScore.getAuthor();
        String descr  = allPurposeScore.getDescription();
        boolean hasTitle  = title  != null && !title.trim().isEmpty();
        boolean hasAuthor = author != null && !author.trim().isEmpty();
        boolean hasDescr  = descr  != null && !descr.trim().isEmpty();
        StringBuilder sb = new StringBuilder();
        if (hasTitle)  sb.append(title);
        if (hasAuthor) sb.append(" (").append(author).append(")");
        if (hasDescr) {
            if (sb.length() > 0) sb.append(": ");
            sb.append(descr);
        }
        return sb.toString();
    }

    public final void updateTextOfButtons() {
        updateWindowTitle();
        // Si s'entra o se surt del mode bateria (pel botó o canviant de pista), el teclat
        // amaga o torna a mostrar el patró de notes seleccionades (només visual).
        if (this.keyboard != null && this.keyboardShownAsDrums != isDrumsMode()) {
            this.keyboardShownAsDrums = isDrumsMode();
            this.keyboard.resetDimensions();
        }

        // Aplica els canvis de paràmetres registrats a la columna actual
        applyChangesAt(getEditingCol());

        // Detecta anacrusa automàticament (primer beat buit → compàs 0)
        if (allPurposeScore != null) detectAnacrusis();

        // Mostra el número de compàs i el beat actual, tenint en
        // compte els canvis de compàs registrats al changeMap.
        int editCol = getEditingCol();
        int[] mb = allPurposeScore.getMeasureAndBeatAt(editCol);
        String pageNo = mb[0] + " (" + mb[1] + ")";
        this.buttons.updatePageNumButton(pageNo);
        String tempo = MyTempo.getPlaybackTempo() + " bpm";
        this.buttons.updateTempoButton(tempo);
        MyTrack track = this.getMixer().getCurrentTrack();
        int volume = Settings.getDefaultVelocity();
        if (track != null) {
            volume = track.getVelocity();
        }
        this.buttons.updateVolumeButton(volumeButtonText(volume));
        String timeSignature = allPurposeScore.params2TimeSignature();
        this.buttons.updateTimeSignatureButton(timeSignature);
        if (this.allPurposeScore != null) {
            String label = this.allPurposeScore.getLabel();
            this.buttons.updateCurrentExerciseButton(label);
        }
        this.buttons.updateCurrentKeyButton(ToneRange.getKeyName(this.allPurposeScore.getMidiKey(), this.allPurposeScore.getScaleMode()));
        this.buttons.setToggleButtonsToProgramValues();
        String name = "";
        int channel = -1;
        String instr = "";
        if (track != null) {
            name = track.getName();
            channel = track.getCurrentChannel();
            instr = (channel == 9)
                    ? I18n.t("mixer.drumsTrack")
                    : SoundWithMidi.getInstrumentMnemonic(SoundWithMidi.getInstrumentInChannel(channel));
            // Transposició de l'instrument (so − dibuix, en semitons): «Glock (24)».
            // Sense transposició o a la bateria, només el nom: «Piano».
            int semis = (channel == 9) ? 0 : -track.getDisplayOffset();
            if (semis != 0) instr += " (" + semis + ")";
        }
//        this.buttons.updateTrackButton(name);
//        this.buttons.updateChannelButton("" + channel);
        this.buttons.updateInstrButton(instr);
        this.buttons.updateThemeButton(dodecagraphone.ui.Tema.actual().nom());
//        this.mixer.refreshMixer();
//        this.buttons.setNeedsDrawing(false);
    }

    // ---------------------------------------------------------------------------
    // Mètodes del mapa de canvis per columna (ScoreChange)
    // ---------------------------------------------------------------------------

    /** Finestra emergent no modal que es mostra mentre hi ha un canvi pendent. */
    private javax.swing.JDialog pendingChangeDialog = null;
    /** Finestra emergent no modal que es mostra mentre s'espera que l'usuari cliqui l'arrel del patró. */
    private javax.swing.JDialog selectingDialog = null;

    /**
     * Desa un canvi pendent i obre el diàleg no modal demanant a l'usuari que
     * faci clic a la columna on vol aplicar el canvi. Equival a cridar la
     * variant de tres arguments amb {@code onPlaceAtStart} a null.
     *
     * @param change      el canvi a col·locar
     * @param description clau I18n (sense prefix) del tipus de canvi per al missatge
     */
    private void setPendingChange(MyGridScore.ScoreChange change, String description) {
        setPendingChange(change, description, null);
    }

    /**
     * Desa un canvi pendent i obre el diàleg no modal de col·locació.
     *
     * @param change      el canvi a col·locar
     * @param description clau I18n (sense prefix) del tipus de canvi per al missatge
     * @param onPlaceAtStart callback opcional executat quan l'usuari prem "A l'inici"
     *        en lloc de l'acció per defecte. Si és null s'usa placePendingChangeAt(0).
     */
    private void setPendingChange(MyGridScore.ScoreChange change, String description, Runnable onPlaceAtStart) {
        this.pendingChange = change;
        this.pendingTransposeStep = 0;
        // Tanca qualsevol diàleg pendent anterior
        if (pendingChangeDialog != null) {
            pendingChangeDialog.dispose();
        }
        // Diàleg no modal: no bloqueja l'usuari, desapareix quan es col·loca el canvi
        javax.swing.JDialog dlg = new javax.swing.JDialog(
                this.getUi(), I18n.t("scoreChange.clickToPlace.title"), false);
        dlg.setDefaultCloseOperation(javax.swing.JDialog.DISPOSE_ON_CLOSE);
        // Les marques que tanquen no van mai a l'inici: el botó les posa al final.
        boolean esRepeticio = !change.repeats.isEmpty();
        boolean aLaBarra = esRepeticio || change.part != null;
        boolean alFinal = esRepeticio && RepeatMarks.isCloser(change.repeats.first());
        javax.swing.JLabel label = new javax.swing.JLabel(
                I18n.f(aLaBarra ? "repeat.clickToPlace" : "scoreChange.clickToPlace", description),
                javax.swing.SwingConstants.CENTER);
        label.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 24, 8, 24));
        // Botó "Inici": col·loca el canvi a la columna 0. És el botó per defecte,
        // de manera que prémer Enter el dispara.
        javax.swing.JButton btnInici = new javax.swing.JButton(
                I18n.t(alFinal ? "repeat.placeAtEnd" : "scoreChange.placeAtStart"));
        btnInici.addActionListener(ev -> {
            if (onPlaceAtStart != null) {
                onPlaceAtStart.run();
            } else {
                // Col·loca a la columna 0 de la PARTITURA sense moure la vista:
                // l'usuari es queda a la pàgina on estava treballant.
                placePendingChangeAt(alFinal ? endBarline() : 0);
            }
        });
        // Cancel·la: descarta el canvi pendent i restaura el que ja s'hagués
        // aplicat abans de col·locar la marca (el volum del track).
        javax.swing.JButton btnCancel = new javax.swing.JButton(I18n.t("btn.cancel"));
        btnCancel.addActionListener(ev -> cancelPendingChange());
        javax.swing.JPanel buttonRow = new javax.swing.JPanel(
                new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 8, 0));
        buttonRow.add(btnInici);
        buttonRow.add(btnCancel);
        javax.swing.JPanel contentPanel = new javax.swing.JPanel(new java.awt.BorderLayout(0, 8));
        contentPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 24, 16, 24));
        contentPanel.add(label, java.awt.BorderLayout.CENTER);
        contentPanel.add(buttonRow, java.awt.BorderLayout.SOUTH);
        dlg.add(contentPanel);
        dlg.getRootPane().setDefaultButton(btnInici);
        // Tancar la finestra equival a cancel·lar: abans el canvi pendent quedava
        // armat i el següent clic a la graella el col·locava sense avisar.
        dlg.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent ev) {
                cancelPendingChange();
            }
        });
        dlg.pack();
        dlg.setLocationRelativeTo(this.getUi());
        dlg.setVisible(true);
        pendingChangeDialog = dlg;
        this.drawFull(true);
    }

    /**
     * [CA] Descarta el canvi pendent sense col·locar cap marca i deixa l'estat
     * tal com era abans d'obrir el diàleg: restaura el volum del track si ja
     * s'havia aplicat, tanca la finestra i refresca els botons.
     * <p>
     * [EN] Discards the pending change without placing any mark and leaves the
     * state as it was before the dialog opened: restores the track velocity if
     * it had already been applied, closes the window and refreshes the buttons.
     */
    private void cancelPendingChange() {
        if (pendingChange == null && pendingChangeDialog == null) return;
        pendingChange = null;
        pendingTransposeStep = 0;
        if (pendingVolumeTrackId >= 0 && pendingVolumePrevVelocity >= 0) {
            MyTrack t = this.getMixer().getTrackFromId(pendingVolumeTrackId);
            if (t != null) t.setVelocity(pendingVolumePrevVelocity);
        }
        clearPendingVolumeUndo();
        if (pendingChangeDialog != null) {
            pendingChangeDialog.dispose();
            pendingChangeDialog = null;
        }
        this.statusLine.setText(scoreStatusText());
        this.updateTextOfButtons();
        this.drawFull(true);
    }

    /**
     * [CA] Text del tip d'una marca: primera línia amb què és i quant val
     * (tempo, tonalitat, volum o transposició), i a sota les accions
     * disponibles. Es compon a partir de les claus existents perquè el text
     * d'accions no s'hagi de duplicar a cada idioma.
     * <p>
     * [EN] Tooltip text for a mark: a first line with what it is and its value
     * (tempo, key, volume or transposition), and the available actions below.
     * Composed from the existing keys so the actions text is not duplicated in
     * every language.
     *
     * @param mark [CA] marca sota el cursor / [EN] mark under the cursor
     * @return [CA] text HTML del tip / [EN] HTML tooltip text
     */
    private String markTipText(MyChordSymbolLine.MarkBox mark) {
        MyGridScore.ScoreChange eff = allPurposeScore.getEffectiveChange(mark.col);
        int trackId = getMixer().getCurrentTrackId();
        MyTrack track = getMixer().getCurrentTrack();
        String info;
        String actionsKey;
        switch (mark.kind) {
            case TEMPO:
                info = I18n.f("scoreChange.mark.info.tempo",
                        "" + (eff.tempo != null ? eff.tempo : Settings.DEFAULT_TEMPO));
                actionsKey = null;
                break;
            case KEY: {
                int mk    = (eff.midiKey   != null) ? eff.midiKey   : ToneRange.getDefaultKey();
                char mode = (eff.scaleMode != null) ? eff.scaleMode : ToneRange.getDefaultMode();
                info = I18n.f("scoreChange.mark.info.key", ToneRange.getKeyName(mk, mode));
                actionsKey = null;
                break;
            }
            case VOLUME: {
                Integer vel = eff.trackVelocities.get(trackId);
                int shown = (vel != null) ? vel
                        : (track != null ? track.getVelocity() : Settings.getDefaultVelocity());
                info = I18n.f("scoreChange.mark.info.volume", "" + shown);
                actionsKey = null;
                break;
            }
            case INSTRUMENT: {
                Integer prog = eff.trackInstruments.get(trackId);
                if (prog == null && track != null) {
                    prog = (track.getBaseProgram() != null) ? track.getBaseProgram()
                            : SoundWithMidi.getInstrumentInChannel(track.getCurrentChannel());
                }
                info = I18n.f("scoreChange.mark.info.instrument",
                        prog != null ? SoundWithMidi.getInstrumentMnemonic(prog) : "?");
                actionsKey = null;
                break;
            }
            case TRANSPOSE: {
                // EN DESÚS: la marca de transposició ja no es dibuixa a la franja (la
                // transposició surt al botó de l'instrument), així que aquest cas no
                // s'assoleix. Es conserva per si la marca torna.
                // Signe de músic (8va): positiu = sona per sobre del que es
                // dibuixa. displayOffset guarda dibuix−so, per això es nega.
                int semis = (track != null) ? -track.getDisplayOffset() : 0;
                info = I18n.f("scoreChange.mark.info.transpose", "" + semis);
                actionsKey = "scoreChange.mark.transpose.tip";
                break;
            }
            case REPEAT:
                info = RepeatMenu.nom(mark.token);
                actionsKey = RepeatMarks.times(mark.token) > 0 || RepeatMarks.endingNumber(mark.token) > 0
                        ? "scoreChange.mark.tip" : "repeat.mark.tip";
                break;
            case PART:
                info = I18n.f("part.mark.info", mark.token);
                actionsKey = "scoreChange.mark.tip";
                break;
            default:
                return I18n.t(mark.col == 0 ? "scoreChange.mark.atStart.tip" : "scoreChange.mark.tip");
        }
        if (actionsKey == null) {
            actionsKey = (mark.col == 0) ? "scoreChange.mark.atStart.tip" : "scoreChange.mark.tip";
        }
        String actions = I18n.t(actionsKey)
                .replace("<html>", "").replace("</html>", "");
        return "<html><b>" + info + "</b><br>" + actions + "</html>";
    }

    /** Oblida el volum previ desat per a un canvi pendent de volum. */
    private void clearPendingVolumeUndo() {
        pendingVolumeTrackId = -1;
        pendingVolumePrevVelocity = -1;
    }

    /**
     * [CA] Retorna els valors vigents immediatament abans de {@code col}, amb
     * els camps no fixats resolts al valor per defecte que faria servir
     * {@code applyChangesAt}. Serveix per decidir si una marca nova aportaria
     * res: si tots els seus camps coincideixen amb aquests, és redundant.
     * <p>
     * [EN] Returns the values in force immediately before {@code col}, with
     * unset fields resolved to the default {@code applyChangesAt} would use.
     * Used to decide whether a new mark adds anything: if all its fields match
     * these, it is redundant.
     *
     * @param col [CA] columna de la marca / [EN] column of the mark
     * @return [CA] valors vigents just abans de col / [EN] values in force just before col
     */
    private MyGridScore.ScoreChange effectiveBeforeCol(int col) {
        MyGridScore.ScoreChange r = (col <= 0)
                ? new MyGridScore.ScoreChange()
                : allPurposeScore.getEffectiveChange(col - 1).copy();
        if (r.tempo == null)         r.tempo         = Settings.DEFAULT_TEMPO;
        if (r.midiKey == null)       r.midiKey       = ToneRange.getDefaultKey();
        if (r.scaleMode == null)     r.scaleMode     = ToneRange.getDefaultMode();
        if (r.nBeatsMeasure == null) r.nBeatsMeasure = allPurposeScore.getBaseNBeatsMeasure();
        if (r.beatFigure == null)    r.beatFigure    = allPurposeScore.getBaseBeatFigure();
        return r;
    }

    /**
     * [CA] Buida de {@code sc} els camps que repeteixen el valor ja vigent a
     * {@code before}. Tonalitat i compàs es tracten en bloc: només es descarten
     * si coincideixen tots els camps del grup, perquè una marca a mitges
     * deixaria la partitura en un estat incoherent.
     * <p>
     * [EN] Clears from {@code sc} the fields that repeat the value already in
     * force in {@code before}. Key and time signature are handled as a block:
     * they are only dropped when every field of the group matches, since a
     * half-written mark would leave the score inconsistent.
     *
     * @param sc     [CA] entrada a netejar / [EN] entry to clean up
     * @param before [CA] valors vigents just abans / [EN] values in force just before
     */
    private void dropRedundantFields(MyGridScore.ScoreChange sc, MyGridScore.ScoreChange before) {
        if (java.util.Objects.equals(sc.tempo, before.tempo)) {
            sc.tempo = null;
        }
        if (java.util.Objects.equals(sc.midiKey, before.midiKey)
                && java.util.Objects.equals(sc.scaleMode, before.scaleMode)) {
            sc.midiKey   = null;
            sc.scaleMode = null;
        }
        if (java.util.Objects.equals(sc.nBeatsMeasure, before.nBeatsMeasure)
                && java.util.Objects.equals(sc.beatFigure, before.beatFigure)
                && java.util.Objects.equals(sc.nColsQuarter, before.nColsQuarter)) {
            sc.nBeatsMeasure = null;
            sc.beatFigure    = null;
            sc.nColsQuarter  = null;
            sc.nColsBeat     = null;
        }
        sc.trackVelocities.entrySet().removeIf(en ->
                java.util.Objects.equals(en.getValue(), before.trackVelocities.get(en.getKey())));
        // Instrument: igual que el vigent just abans, o, si no hi havia cap marca, el de base.
        sc.trackInstruments.entrySet().removeIf(en -> {
            Integer prev = before.trackInstruments.get(en.getKey());
            if (prev == null) {
                MyTrack t = this.getMixer().getTrackFromId(en.getKey());
                prev = (t != null) ? t.getBaseProgram() : null;
            }
            return java.util.Objects.equals(en.getValue(), prev);
        });
    }

    /**
     * Si hi ha un canvi pendent, el col·loca a la columna indicada, neteja
     * l'estat pendent i restaura el text de la barra d'estat.
     *
     * @param col columna de partitura on col·locar el canvi
     * @return true si s'ha col·locat un canvi pendent
     */
    private boolean placePendingChangeAt(int col) {
        if (pendingChange == null) return false;
        boolean esRepeticio = !pendingChange.repeats.isEmpty();
        // Snap a l'inici de compàs per a canvis de tempo, tonalitat i compàs.
        // Per a canvis de volum purs (trackVelocities), s'aplica a la columna exacta.
        boolean isVolumeOnly = pendingChange.tempo == null && pendingChange.midiKey == null
                && pendingChange.scaleMode == null && pendingChange.nBeatsMeasure == null
                && pendingChange.beatFigure == null && pendingChange.nColsQuarter == null
                && pendingChange.nColsBeat == null
                && !pendingChange.trackVelocities.isEmpty();
        // L'instrument, com el volum, s'aplica a la columna exacta.
        boolean isInstrumentOnly = pendingChange.tempo == null && pendingChange.midiKey == null
                && pendingChange.scaleMode == null && pendingChange.nBeatsMeasure == null
                && pendingChange.beatFigure == null && pendingChange.nColsQuarter == null
                && pendingChange.nColsBeat == null
                && pendingChange.trackVelocities.isEmpty()
                && !pendingChange.trackInstruments.isEmpty();
        if (esRepeticio) {
            col = snapRepeatMark(col, pendingChange.repeats.first(), pendingExact);
        } else if (pendingChange.part != null) {
            col = snapRepeatMark(col, "", pendingExact);
        } else if (!isVolumeOnly && !isInstrumentOnly) {
            col = allPurposeScore.getFirstColOfCurrentMeasure(col);
        }
        // La primera marca d'instrument d'una pista fixa el seu instrument de base (el que té
        // ara el canal): és el que es desa i al qual es torna abans de la primera marca.
        for (Integer trId : pendingChange.trackInstruments.keySet()) {
            MyTrack bt = this.getMixer().getTrackFromId(trId);
            if (bt != null && bt.getBaseProgram() == null && bt.getCurrentChannel() != 9) {
                bt.setBaseProgram(SoundWithMidi.getInstrumentInChannel(bt.getCurrentChannel()));
            }
        }
        // Valors vigents immediatament abans d'aquesta columna. Es calcula ABANS
        // de transposar: transpose() desplaça els midiKey de tot el changeMap i
        // la referència ja no seria comparable amb el valor que l'usuari ha entrat.
        MyGridScore.ScoreChange beforeCol = effectiveBeforeCol(col);
        // Si hi ha un canvi de to pendent, preguntar si cal transposar les notes.
        int appliedTransposeStep = 0;
        boolean appliedTransposeNotes = false;
        if (pendingTransposeStep != 0) {
            int step = pendingTransposeStep;
            pendingTransposeStep = 0;
            // Amunt i avall porten a la MATEIXA tonalitat: es diferencien només
            // en el registre, una octava. Normalitzem el pas a 0..11 (amunt) i
            // al seu equivalent negatiu (avall).
            int up   = ((step % 12) + 12) % 12;
            int down = up - 12;
            int res = MyDialogs.demanaTransposicio(
                    I18n.t("keyButton.transposeConfirm"),
                    I18n.t("keyButton.transposeConfirm.title"));
            if (res == 1) {
                appliedTransposeStep  = up;
                appliedTransposeNotes = true;
            } else if (res == 2) {
                appliedTransposeStep  = down;
                appliedTransposeNotes = true;
            } else {
                appliedTransposeStep  = step;
                appliedTransposeNotes = false;
            }
            if (appliedTransposeNotes) {
                allPurposeScore.transpose(appliedTransposeStep);
            } else {
                // Les notes no es transposen, però el choice sí segueix la nova tonalitat
                allPurposeScore.getChoice().transposeChoice(appliedTransposeStep);
                allPurposeScore.updateStripsNKeyboard();
            }
        }
        // Undo: desem l'entrada sencera abans i després del merge, no el delta,
        // perquè el redo no perdi els camps que ja hi havia en aquella columna.
        MyGridScore.ScoreChange oldEntry = allPurposeScore.getChangeMap().get(col);
        oldEntry = (oldEntry == null) ? null : oldEntry.copy();
        // Merge sobre una còpia i després descarta els camps que repeteixen el
        // valor ja vigent: una marca que no canvia res no s'ha de col·locar, i
        // si a la columna n'hi havia una d'igual, ha de desaparèixer.
        MyGridScore.ScoreChange merged = (oldEntry == null)
                ? new MyGridScore.ScoreChange()
                : oldEntry.copy();
        // Un final de repetició en substitueix un altre: només canvia quantes vegades sona.
        if (esRepeticio && RepeatMarks.times(pendingChange.repeats.first()) > 0) {
            merged.repeats.removeIf(t -> RepeatMarks.times(t) > 0);
        }
        merged.mergeFrom(pendingChange);
        dropRedundantFields(merged, beforeCol);
        allPurposeScore.putScoreChange(col, merged);
        MyGridScore.ScoreChange newEntry = allPurposeScore.getChangeMap().get(col);
        newEntry = (newEntry == null) ? null : newEntry.copy();
        boolean entryChanged = (oldEntry == null) ? (newEntry != null) : !oldEntry.sameAs(newEntry);
        if (entryChanged || appliedTransposeStep != 0) {
            afegirEvent(new ScoreChangeEvent(this, col, oldEntry, newEntry,
                    appliedTransposeStep, appliedTransposeNotes));
        }
        // Reseteja playbackTempo només si la marca és a la posició actual o abans;
        // si és posterior al playbar el tempo en viu no canvia fins que s'hi arriba.
        if (pendingChange.tempo != null && col <= getEditingCol()) {
            MyTempo.setTempo(pendingChange.tempo);
        }
        pendingChange = null;
        clearPendingVolumeUndo();
        // Tanca el diàleg informatiu
        if (pendingChangeDialog != null) {
            pendingChangeDialog.dispose();
            pendingChangeDialog = null;
        }
        refreshAfterChangeMapEdit(col);
        return true;
    }

    /**
     * [CA] Refresc complet de l'estat i la vista després d'escriure al
     * {@code changeMap}: base de timing (columna 0), marca de fi de partitura,
     * franja d'acords, càmera, barra d'estat i botons.
     * <p>
     * [EN] Full state and view refresh after writing to the {@code changeMap}:
     * timing base (column 0), end-of-score marker, chord strip, camera, status
     * line and buttons.
     *
     * @param col [CA] columna afectada / [EN] affected column
     */
    private void refreshAfterChangeMapEdit(int col) {
        // Si el canvi és a la columna 0 actualitzem també la base de timing i la doble barra
        if (col == 0) {
            allPurposeScore.freezeBaseTimingParams();
            // Sincronitza numBeatsMeasure amb el nou compàs base abans de calcular stopCol
            // (freezeBaseTimingParams no actualitza numBeatsMeasure, ho fa applyChangesAt,
            // però applyChangesAt s'executa més tard, dins updateTextOfButtons).
            // Patró idèntic al de loadScore (línies 3903-3913).
            MyGridScore.ScoreChange sc0bm = allPurposeScore.getEffectiveChange(0);
            if (sc0bm != null) {
                if (sc0bm.nBeatsMeasure != null) allPurposeScore.setNumBeatsMeasure(sc0bm.nBeatsMeasure);
                if (sc0bm.beatFigure    != null) allPurposeScore.setBeatFigure(sc0bm.beatFigure);
            }
            allPurposeScore.updateStopMarker();
        }
        needsSaving = true;
        // Redibuixa la franja d'acords (nova marca) i la graella (línies de beat/compàs)
        this.myChordSymbolLine.setNeedsDrawing(true);
        this.myChordSymbolLine.drawFullChordLineInOffscreen();
        this.cam.drawFullCamInOffscreen();
        this.statusLine.setText(scoreStatusText());
        this.updateTextOfButtons();
        // applyChangesAt (cridat des d'updateTextOfButtons) pot haver canviat nMeasuresCam.
        // Si getnColsCam() difereix de cam.getnCols(), redimensionem la càmera.
        // Nota: freezeBaseTimingParams (per col==0) fa el resize des de Settings.nBeatsMeasure
        // base; aquí resolem el cas general (col>0 i/o nMeasuresCam canviat).
        int newNCols = Settings.getnColsCam();
        if (cam != null && cam.getnCols() != newNCols) {
            int firstColToDraw = Math.max(0, allPurposeScore.getCurrentCol() - cam.getnCols());
            cam.setnCols(newNCols);
            allPurposeScore.setCurrentCol(firstColToDraw + newNCols);
            allPurposeScore.refreshFixedColsPerPage();
            // Redibuixa els offscreens amb el nou layout
            allPurposeScore.drawFullGridinOffscreen();
            redrawChordLine();
        }
        this.drawFull(true);
    }

    /**
     * [CA] Escriu (o esborra) l'entrada sencera del {@code changeMap} a la
     * columna indicada i refresca la vista. A diferència del workflow de canvi
     * pendent, no fusiona ni registra cap event: l'usen els events d'undo/redo
     * i l'edició/esborrat de marques, que ja gestionen el seu propi event.
     * <p>
     * [EN] Writes (or removes) the whole {@code changeMap} entry at the given
     * column and refreshes the view. Unlike the pending-change workflow it
     * neither merges nor records an event: used by the undo/redo events and by
     * mark editing/deletion, which record their own event.
     *
     * @param col [CA] columna de partitura / [EN] score column
     * @param sc  [CA] entrada nova (null o buida = esborrar) / [EN] new entry (null or empty = remove)
     */
    public void applyScoreChangeAt(int col, MyGridScore.ScoreChange sc) {
        allPurposeScore.putScoreChange(col, sc);
        // El tempo en viu només segueix la marca si aquesta és a la posició
        // actual o abans (mateix criteri que placePendingChangeAt), i només si
        // el tempo efectiu ha canviat (així un canvi de volum o de to no
        // descarta l'ajust Spd+/Spd-).
        if (col <= getEditingCol()) {
            MyGridScore.ScoreChange eff = allPurposeScore.getEffectiveChange(col);
            int effTempo = (eff.tempo != null) ? eff.tempo : Settings.DEFAULT_TEMPO;
            if (effTempo != MyTempo.getTempo()) {
                MyTempo.setTempo(effTempo);
            }
        }
        refreshAfterChangeMapEdit(col);
    }

    /**
     * [CA] Aplica la transposició associada a una marca de tonalitat, sense
     * registrar cap event (l'event de la marca ja la desfà). Si
     * {@code notes} és fals només es transposa el {@code choice}, com fa el
     * workflow de canvi pendent quan l'usuari respon que no vol transportar.
     * <p>
     * [EN] Applies the transposition associated with a key mark, without
     * recording an event (the mark's own event reverses it). When {@code notes}
     * is false only the {@code choice} is transposed, mirroring the
     * pending-change workflow when the user declines transposing.
     *
     * @param step  [CA] semitons (positiu = amunt) / [EN] semitones (positive = up)
     * @param notes [CA] cert per transposar també les notes / [EN] true to transpose the notes too
     */
    public void applyMarkTranspose(int step, boolean notes) {
        if (notes) {
            transposeWithoutUndo(step);
        } else {
            allPurposeScore.getChoice().transposeChoice(step);
            allPurposeScore.updateStripsNKeyboard();
        }
    }

    /**
     * [CA] Còpia de l'entrada del changeMap a la columna indicada, o una entrada
     * BUIDA si no n'hi ha cap. Els camps buits els resol després qui la fa
     * servir: l'edició d'una marca hi posa el valor vigent, i el dibuix de les
     * marques de la columna 0 fa el seu propi fallback als valors per defecte.
     * Com que és una còpia, modificar-la no toca el changeMap.
     * <p>
     * [EN] A copy of the changeMap entry at the given column, or an EMPTY entry
     * if there is none. Empty fields are resolved by the caller: mark editing
     * fills in the value in force, and the column-0 mark drawing does its own
     * fallback to the defaults. Being a copy, changing it does not touch the
     * changeMap.
     *
     * @param col [CA] columna de partitura / [EN] score column
     * @return [CA] còpia de l'entrada, o una de buida / [EN] copy of the entry, or an empty one
     */
    private MyGridScore.ScoreChange markEntryAt(int col) {
        MyGridScore.ScoreChange sc = allPurposeScore.getChangeMap().get(col);
        return (sc == null) ? new MyGridScore.ScoreChange() : sc.copy();
    }

    /**
     * [CA] Edita la marca de canvi seleccionada: demana el nou valor amb el
     * mateix diàleg que el botó corresponent, prefixat amb el valor actual, i
     * l'aplica amb undo. L'edició d'una marca de to no transposa les notes:
     * l'usuari està corregint una marca ja col·locada, no fent un canvi de to nou.
     * <p>
     * [EN] Edits the selected change mark: asks for the new value with the same
     * dialog as the matching button, pre-filled with the current value, and
     * applies it with undo support. Editing a key mark does not transpose the
     * notes: the user is correcting an existing mark, not making a new key change.
     * <p>
     * [CA] La guarda de {@code TRANSPOSE} és codi en desús: aquesta marca ja no es
     * dibuixa ni es pot seleccionar, però es conserva per si torna.
     * [EN] The {@code TRANSPOSE} guard is unused code: that mark is no longer
     * drawn or selectable; kept in case it returns.
     */
    public void editSelectedMark() {
        if (selectedMarkKind == null) return;
        // La transposició ve de l'instrument de la pista, no del changeMap:
        // és informativa i no s'edita des de la marca.
        if (selectedMarkKind == MyChordSymbolLine.MarkKind.TRANSPOSE) {
            clearMarkSelection();
            return;
        }
        int col = selectedMarkCol;
        MyGridScore.ScoreChange oldEntry = allPurposeScore.getChangeMap().get(col);
        oldEntry = (oldEntry == null) ? null : oldEntry.copy();
        MyGridScore.ScoreChange newEntry = markEntryAt(col);

        switch (selectedMarkKind) {
            case PART: {
                String titol = RepeatMenu.demanaPart(this, newEntry.part);
                if (titol == null || titol.equals(newEntry.part)) return;
                newEntry.part = titol;
                break;
            }
            case REPEAT: {
                String nova = RepeatMenu.concreta(this, selectedMarkToken, selectedMarkToken);
                if (nova == null || nova.equals(selectedMarkToken)) return;
                newEntry.repeats.remove(selectedMarkToken);
                newEntry.repeats.add(nova);
                break;
            }
            case TEMPO: {
                int cur = (newEntry.tempo != null) ? newEntry.tempo : Settings.DEFAULT_TEMPO;
                String input = MyDialogs.mostraInputDialog(
                        I18n.t("MyController.onTempoButtonPressed.prompt"),
                        I18n.t("MyController.onTempoButtonPressed.title"),
                        String.valueOf(cur));
                if (input == null) return;
                try {
                    int requested = Integer.parseInt(input.trim());
                    newEntry.tempo = Math.max(0, Math.min(Settings.MAX_BPM, requested));
                } catch (NumberFormatException e) {
                    MyDialogs.mostraError(
                            I18n.f("MyController.onTempoButtonPressed.invalidInput", input),
                            I18n.t("MyController.dialog.error.title"));
                    return;
                }
                break;
            }
            case KEY: {
                int  curKey  = (newEntry.midiKey   != null) ? newEntry.midiKey   : ToneRange.getDefaultKey();
                char curMode = (newEntry.scaleMode != null) ? newEntry.scaleMode : ToneRange.getDefaultMode();
                String curName;
                try { curName = ToneRange.getKeyName(curKey, curMode); }
                catch (Exception e) { curName = ""; }
                String input = MyDialogs.mostraInputDialog(
                        I18n.t("keyButton.prompt"), I18n.t("keyButton.title"), curName);
                if (input == null || input.isBlank()) return;
                char mode = ToneRange.getScaleMode(input);
                int newMidiKey = ToneRange.getMidiKey(input);
                if (mode == ' ' || newMidiKey < 0) {
                    MyDialogs.mostraError(
                            I18n.f("keyButton.invalidInput", input),
                            I18n.t("MyController.dialog.error.title"));
                    return;
                }
                newEntry.midiKey   = newMidiKey;
                newEntry.scaleMode = mode;
                break;
            }
            case VOLUME: {
                int trackId = this.getMixer().getCurrentTrackId();
                Integer curVel = newEntry.trackVelocities.get(trackId);
                if (curVel == null) curVel = this.getMixer().getCurrentTrack().getVelocity();
                String input = MyDialogs.mostraInputDialog(
                        I18n.t("MyController.onVolumeButtonPressed.prompt"),
                        I18n.t("MyController.onVolumeButtonPressed.title"),
                        String.valueOf(curVel));
                if (input == null) return;
                try {
                    int requested = Integer.parseInt(input.trim());
                    newEntry.trackVelocities.put(trackId, Math.max(0, Math.min(127, requested)));
                } catch (NumberFormatException e) {
                    MyDialogs.mostraError(
                            I18n.f("MyController.onVolumeButtonPressed.invalidInput", input),
                            I18n.t("MyController.dialog.error.title"));
                    return;
                }
                break;
            }
            case INSTRUMENT: {
                int trackId = this.getMixer().getCurrentTrackId();
                int chan = this.mixer.getCurrentChannelOfCurrentTrack();
                String opcio = MyDialogs.showDialog(this.getUi(),
                        I18n.f("MyController.instr.change.prompt", chan),
                        I18n.t("MyController.instr.change.title"),
                        SoundWithMidi.getInstrumentsStringList());
                if (opcio == null || opcio.trim().isEmpty()) return;
                try {
                    newEntry.trackInstruments.put(trackId, Integer.parseInt(opcio.trim().split(" ")[0]));
                    MyTrack bt = this.getMixer().getTrackFromId(trackId);
                    if (bt != null && bt.getBaseProgram() == null && chan != 9) {
                        bt.setBaseProgram(SoundWithMidi.getInstrumentInChannel(bt.getCurrentChannel()));
                    }
                } catch (NumberFormatException e) {
                    return;
                }
                break;
            }
        }
        afegirEvent(new ScoreChangeEvent(this, col, oldEntry, newEntry));
        applyScoreChangeAt(col, newEntry);
        // L'edició acaba el treball sobre la marca: deixar-la ressaltada feia
        // pensar que encara hi havia una acció pendent.
        clearMarkSelection();
    }

    /**
     * [CA] Esborra la marca de canvi seleccionada. Les marques de la columna 0
     * són la base de la partitura i no es poden esborrar (només editar): en
     * aquest cas es mostra un avís i no es fa res.
     * <p>
     * [EN] Deletes the selected change mark. Column-0 marks are the score's
     * baseline and cannot be deleted (only edited): in that case a tip is shown
     * and nothing happens.
     * <p>
     * [CA] La línia de {@code TRANSPOSE} és codi en desús: aquesta marca ja no es
     * dibuixa ni es pot seleccionar, però es conserva per si torna.
     * [EN] The {@code TRANSPOSE} line is unused code (the mark is no longer
     * drawn or selectable); kept in case it returns.
     *
     * @return [CA] cert si hi havia una marca seleccionada (el clic/tecla queda
     *         consumit) / [EN] true if a mark was selected (key consumed)
     */
    public boolean deleteSelectedMark() {
        if (selectedMarkKind == null) return false;
        if (selectedMarkKind == MyChordSymbolLine.MarkKind.TRANSPOSE) return true;
        int col = selectedMarkCol;
        if (col == 0 && selectedMarkKind != MyChordSymbolLine.MarkKind.REPEAT
                && selectedMarkKind != MyChordSymbolLine.MarkKind.PART) {
            double tipX = Settings.getScreenWidth() / 2.0;
            double tipY = Settings.getChordFirstRow() * Settings.getRowHeight() + 30;
            this.buttons.hideTip();
            this.buttons.showCustomTip(I18n.t("mark.delete.notAtStart.tip"), tipX, tipY);
            this.lastTipButton = -1;
            return true;
        }
        MyGridScore.ScoreChange oldEntry = allPurposeScore.getChangeMap().get(col);
        if (oldEntry == null) return true;
        oldEntry = oldEntry.copy();
        MyGridScore.ScoreChange newEntry = oldEntry.copy();
        switch (selectedMarkKind) {
            case REPEAT:
                newEntry.repeats.remove(selectedMarkToken);
                break;
            case PART:
                newEntry.part = null;
                break;
            case TEMPO:
                newEntry.tempo = null;
                break;
            case KEY:
                newEntry.midiKey   = null;
                newEntry.scaleMode = null;
                break;
            case VOLUME:
                newEntry.trackVelocities.remove(this.getMixer().getCurrentTrackId());
                break;
            case INSTRUMENT:
                newEntry.trackInstruments.remove(this.getMixer().getCurrentTrackId());
                break;
        }
        selectedMarkCol  = -1;
        selectedMarkKind = null;
        selectedMarkToken = null;
        afegirEvent(new ScoreChangeEvent(this, col, oldEntry, newEntry));
        applyScoreChangeAt(col, newEntry);
        return true;
    }

    /**
     * [CA] Col·loca el canvi pendent a la columna 0 de la partitura, que és
     * l'acció del botó "A l'inici" del diàleg.
     * <p>
     * [EN] Places the pending change at score column 0, the action of the
     * dialog's "At the beginning" button.
     *
     * @return [CA] cert si hi havia un canvi pendent / [EN] true if there was a pending change
     */
    public boolean placePendingChangeAtStart() {
        return placePendingChangeAt(0);
    }

    /**
     * [CA] Indica si hi ha un canvi pendent de col·locar.
     * <p>
     * [EN] Returns whether there is a change waiting to be placed.
     *
     * @return [CA] cert si hi ha canvi pendent / [EN] true if a change is pending
     */
    public boolean isPendingChangeActive() {
        return pendingChange != null;
    }

    /**
     * Col·loca el canvi pendent a la columna del playBar (editingCol).
     * Es crida amb <b>Ctrl+Enter</b>: Enter sol fa el que diu el botó per
     * defecte del diàleg, que és col·locar a la columna 0
     * ({@link #placePendingChangeAtStart()}).
     *
     * @return true si hi havia un canvi pendent i s'ha col·locat
     */
    public boolean placePendingChangeAtPlayBar() {
        if (pendingChange == null) return false;
        return placePendingChangeAt(getEditingCol());
    }

    /**
     * Retorna la columna de partitura que correspon a la posició actual de la playbar.
     *
     * @return columna de partitura actual (mínim 0)
     */
    private int getEditingCol() {
        int camPBar = cam.getPlayBar();
        int col = allPurposeScore.getScoreCol(camPBar)
                  + allPurposeScore.getDelay(!allPurposeScore.isUseScreenKeyboardRight());
        return Math.max(0, col);
    }

    /**
     * Aplica els canvis de paràmetres globals efectius a la columna indicada.
     * <b>Sempre assigna un valor</b> a tempo, tonalitat, mode, compàs i figura
     * del beat: el de la marca vigent si n'hi ha, i si no el valor per defecte.
     * Això és el que fa que tornar enrere d'una marca restauri els valors
     * anteriors en lloc de deixar-los encallats. Les velocitats del changeMap
     * també s'apliquen sempre, no només durant la reproducció.
     *
     * @param col columna de partitura
     */
    public void applyChangesAt(int col) {
        MyGridScore.ScoreChange sc = allPurposeScore.getEffectiveChange(col);
        // Apliquem sempre un valor (el del canvi o el per defecte), igual que fem amb
        // el compàs, perquè tornar enrere restauri els valors anteriors a la marca.
        // Amb marca explícita de tempo: setTempo reseteja scoreTempo i playbackTempo
        // (la marca de partitura substitueix qualsevol ajust Spd+/Spd-).
        // Sense marca explícita: setScoreTempo preserva playbackTempo (Spd+/Spd-
        // funciona tant fora com durant la reproducció).
        int resolvedTempo = sc.tempo != null ? sc.tempo : Settings.DEFAULT_TEMPO;
        if (sc.tempo != null) {
            MyTempo.setTempo(resolvedTempo);
        } else {
            MyTempo.setScoreTempo(resolvedTempo);
        }
        allPurposeScore.setMidiKey(sc.midiKey != null
                ? sc.midiKey
                : ToneRange.getDefaultKey());
        allPurposeScore.setScaleMode(sc.scaleMode != null
                ? sc.scaleMode
                : ToneRange.getDefaultMode());
        // Compàs: sempre apliquem un valor (el del canvi o el base), per garantir
        // que tornar enrere restauri el compàs original i no deixi el canvi encallat.
        // NO actualitzem Settings.nBeatsMeasure ni Settings.nColsBeat: el layout
        // (colWidth, nColsCam) es basa sempre en el compàs base (col 0), gestionat
        // per freezeBaseTimingParams(). Això garanteix colWidth constant en partitures
        // amb canvis de compàs mid-score.
        allPurposeScore.setNumBeatsMeasure(sc.nBeatsMeasure != null
                ? sc.nBeatsMeasure
                : allPurposeScore.getBaseNBeatsMeasure());
        allPurposeScore.setBeatFigure(sc.beatFigure != null
                ? sc.beatFigure
                : allPurposeScore.getBaseBeatFigure());
        // nColsQuarter i nColsBeat: tampoc s'apliquen a Settings per no alterar getColWidth().
        // computeBeatMeasureLines() llegeix sc.nColsBeat directament del changeMap.
        if (sc.nMeasuresCam != null) {
            Settings.setnMeasuresCam(sc.nMeasuresCam);
        }
        // Les velocitats del changeMap s'apliquen sempre, també en edició: amb
        // Vol+/Vol- editant la marca vigent, la marca ÉS el volum de la partitura
        // i el botó ha de mostrar el mateix tant navegant com reproduint.
        for (java.util.Map.Entry<Integer, Integer> e : sc.trackVelocities.entrySet()) {
            MyTrack t = getMixer().getTrackFromId(e.getKey());
            if (t != null) {
                t.setVelocity(e.getValue());
                if (e.getKey() == getMixer().getCurrentTrackId()) {
                    this.buttons.updateVolumeButton(volumeButtonText(e.getValue()));
                }
            }
        }
        // Durant la reproducció els instruments els porta el bucle de play (amb un pas d'avançada): si
        // s'hi apliquessin també aquí, els canvis de programa es repetirien i es trepitjarien.
        if (!cam.isPlaying()) applyInstrumentsAt(sc);
    }

    /**
     * [CA] Posa a cada pista amb marques d'instrument el de la marca vigent a la columna (el de
     * base abans de la primera). Només toca el sintetitzador si el programa canvia. La reproducció
     * ho crida <b>abans</b> de fer sonar cada columna: si no, la nota de la columna de la marca
     * sonava encara amb l'instrument anterior.
     * <p>
     * [EN] Sets each track with instrument marks to the one in force at the column. Playback calls
     * it before sounding each column.
     */
    private void applyInstrumentsAt(MyGridScore.ScoreChange sc) {
        // Instruments: cada pista amb marques d'instrument sona amb el de la marca vigent, i
        // amb el de base abans de la primera. Només es toca el sintetitzador si canvia.
        for (MyTrack t : getMixer().getTracks()) {
            Integer base = t.getBaseProgram();
            if (base == null || t.isDeleted() || t.getCurrentChannel() == 9) continue;
            Integer target = sc.trackInstruments.get(t.getId());
            int prog = (target != null) ? target : base;
            int chan = t.getCurrentChannel();
            if (SoundWithMidi.getInstrumentInChannel(chan) != prog) {
                SoundWithMidi.assignInstToChannel(chan, prog);
                SoundWithMidi.runProgramChange(chan, prog);
            }
            // L'offset (el so de les notes) segueix SEMPRE el programa vigent, també quan el canal ja
            // el tenia (en carregar, el del primer PROGRAM_CHANGE pot no ser el de la marca).
            int off = InstrumentRange.calcDisplayOffset(prog, ToneRange.getLowestMidi(), ToneRange.getHighestMidi());
            if (t.getDisplayOffset() != off) t.setDisplayOffset(off);
        }
    }

    /**
     * [CA] Construeix el nom que es proposa en desar: el títol de la partitura,
     * un guió baix i la tonalitat tal com surt al botó de to (majúscula inicial
     * si és major, minúscula si és menor), més l'extensió. Els caràcters que no
     * valen en un nom de fitxer es substitueixen per guions baixos. Si la
     * partitura no té títol, la base és "partitura".
     * <p>
     * [EN] Builds the name proposed when saving: the score title, an underscore
     * and the key as shown on the key button (initial capital for major,
     * lowercase for minor), plus the extension. Characters that are not valid
     * in a file name are replaced with underscores. If the score has no title,
     * the base is "partitura".
     *
     * @param extension [CA] Extensió amb el punt, p.ex. {@code ".ddcgr.mid"} /
     *                  [EN] Extension including the dot, e.g. {@code ".ddcgr.mid"}
     * @return [CA] Nom de fitxer proposat / [EN] Proposed file name
     */
    private String defaultFileName(String extension) {
        String base = allPurposeScore.getTitle();
        if (base == null || base.isBlank()) base = "partitura";
        String key = ToneRange.getKeyName(allPurposeScore.getMidiKey(),
                allPurposeScore.getScaleMode());
        return (base.trim() + "_" + key)
                .replaceAll("[^\\p{L}\\p{N}\\-._ ]", "_") + extension;
    }

    /**
     * [CA] Desa la partitura en un fitxer MIDI. <b>Abans</b> de demanar el nom
     * del fitxer, si hi ha pistes amagades amb contingut —tracks normals, i també
     * la d'acords (si hi ha símbols) i la de bateria— mostra la consulta de
     * {@link MyDialogs#demanaPistesAmagades}: Cancel·lar (no es desa res),
     * Continuar (només les visibles), Salvar-les totes o Tria. Una pista visible
     * es desa sense preguntar; res no es recorda d'un desat a l'altre. La
     * resposta arriba a {@code MyAllPurposeScore.composeSequence} com a conjunt
     * d'ids d'amagades a desar; el de la pista d'acords decideix també si se'n
     * desen les notes MIDI.
     * <p>
     * [EN] Saves the score to a MIDI file. <b>Before</b> asking for the file
     * name, if there are hidden tracks with content —normal tracks, plus the
     * chord track (if there are symbols) and the drums track— it shows the
     * {@link MyDialogs#demanaPistesAmagades} query: Cancel (save nothing),
     * Continue (visible ones only), Save them all or Choose. A visible track is
     * saved without asking; nothing is remembered between saves. The answer
     * reaches {@code MyAllPurposeScore.composeSequence} as the set of hidden
     * track ids to save; the chord track id also decides whether its MIDI notes
     * are written.
     *
     * @param fitxer [CA] ruta de sortida, o {@code ""} per demanar-la /
     *               [EN] output path, or {@code ""} to ask for it
     */
    public void saveScore(String fitxer) {
        // La consulta de pistes amagades va ABANS de demanar el nom del fitxer:
        // cancel·lar-la no ha de deixar l'usuari havent triat un nom per res.
        // Cada pista (acords i bateria també) segueix la mateixa regla: si és
        // visible es desa; si és amagada i té contingut, es pregunta a cada
        // desat, que és on es perdrien dades en silenci. Res no es recorda.
        this.allPurposeScore.refreshTrackNoteCounts();
        java.util.List<MyTrack> amagades = new java.util.ArrayList<>();
        for (MyTrack t : this.mixer.getTracks()) {
            if (!t.isVisible() && !t.isDeleted() && t.getnNotes() > 0) amagades.add(t);
        }
        MyTrack chordTr = this.mixer.getChordTrack();
        boolean chordsExist = this.allPurposeScore.hasAnyChords() && chordTr != null;
        // Pels acords no es pregunta mai: els símbols es desen sempre, i les notes, si la pista es veu.
        boolean saveChordMidi = chordsExist && chordTr.isVisible();
        MyTrack drumsTr = this.mixer.getDrumsTrack();
        if (drumsTr != null && !drumsTr.isVisible() && drumsTr.getnNotes() > 0) amagades.add(drumsTr);
        java.util.Set<Integer> extra = java.util.Collections.emptySet();
        if (!amagades.isEmpty()) {
            extra = MyDialogs.demanaPistesAmagades(amagades,
                    this.mixer.getChordTrackId(), this.mixer.getDrumsTrackId());
            if (extra == null) return;   // Cancel·lat: no es desa res
        }
        if ("".equals(fitxer)) {
            String defMidi = defaultFileName(FitxerPartitura.esMusicXml(this.currentMidiFile) ? ".ddcgr.mxl" : ".ddcgr.mid");
            fitxer = MyDialogs.seleccionaFitxerEscriptura(null, defMidi, "mid");
        }
        if (fitxer == null || "".equals(fitxer)) {
            return;
        }
        // La doble barra (stopCol) es recalcula NOMÉS en reproduir i en desar.
        allPurposeScore.updateStopMarker();
        this.getUi().getPanel().repinta(true);
        File file = new File(fitxer);
        if (file.exists()) {
            int resposta = JOptionPane.showConfirmDialog(
                    null,
                    I18n.t("file.overwrite"),
//                    "El fitxer ja existeix.\nVols sobreescriure?",
                    I18n.t("MyController.dialog.confirm.title"),
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (resposta == JOptionPane.NO_OPTION) {
                return;
            }
        }
        this.stop();
        this.buttons.stopPlayButton();
        int perdudes;
        try {
            perdudes = FitxerPartitura.desa(this.allPurposeScore.composeSequence(saveChordMidi, extra),
                    file, Settings.getnColsQuarter());
        } catch (IOException | InvalidMidiDataException | RuntimeException e) {
            e.printStackTrace();
            MyDialogs.mostraError(I18n.f("save.error", fitxer), I18n.t("MyController.dialog.error.title"));
            return;   // la partitura continua pendent de desar
        }
        this.currentMidiFile = fitxer;
        this.needsSaving = false;
        if (perdudes > 0) {
            MyDialogs.mostraMissatge(I18n.f("save.mxl.lostLyrics", perdudes), I18n.t("save.mxl.title"));
        }
    }

    public static String obtenirExtensio(String nomFitxer) {
        // Comprovar si hi ha un punt al nom del fitxer
        int lastIndexOfDot = nomFitxer.lastIndexOf('.');

        // Si hi ha punt i no és al principi del nom
        if (lastIndexOfDot > 0 && lastIndexOfDot < nomFitxer.length() - 1) {
            return nomFitxer.substring(lastIndexOfDot + 1).toLowerCase();  // Retornar l'extensió
        } else {
            return "";  // Retornar buit si no té extensió
        }
    }

    /** Retorna la mida inicial del buffer: max(initialCurrentCol, endOfContent) + 2 pàgines. */
    private int computeInitialBufferSize(int endOfContent) {
        boolean left = !allPurposeScore.isUseScreenKeyboardRight();
        int initCol = Math.max(0, Settings.getInitialCurrentCol(left, allPurposeScore));
        int colsPerPage = allPurposeScore.getFixedColsPerPage();
        return Math.max(initCol, endOfContent) + 2 * colsPerPage;
    }

    /** [CA] L'última columna amb algun esdeveniment. / [EN] Last column holding any event. */
    private static int lastColOf(MidiColumnes mc) {
        long lastTick = 0;
        for (Track t : mc.seq.getTracks()) {
            if (t.size() > 0) lastTick = Math.max(lastTick, t.get(t.size() - 1).getTick());
        }
        return mc.col(lastTick);
    }

    /**
     * [CA] El camí de la reproducció, o {@code null} si no hi ha marques de repetició. Es calcula
     * cada cop: només depèn de la partitura i no cal tenir-lo al dia.
     * [EN] The playback path, or {@code null} without repeat marks. Computed on demand.
     */
    public RepeatPlan getRepeatPlan() {
        if (allPurposeScore == null || !dodecagraphone.model.mxl.Repeticions.nHiHa(allPurposeScore.getChangeMap())) return null;
        int[] cap = allPurposeScore.contentRange();
        for (Map.Entry<Integer, MyGridScore.ScoreChange> e : allPurposeScore.getChangeMap().entrySet()) {
            if (!e.getValue().repeats.isEmpty()) cap[1] = Math.max(cap[1], e.getKey());
        }
        int n = allPurposeScore.getNumCols();
        boolean[] barra = new boolean[n + 1];
        allPurposeScore.computeBeatMeasureLines(n + 1, null, barra);
        List<Integer> barres = new ArrayList<>();
        int fi = n;
        for (int c = 0; c <= n; c++) {
            if (!barra[c]) continue;
            barres.add(c);
            if (c > 0 && c >= cap[1]) { fi = c; break; }
        }
        int temps = allPurposeScore.getBaseNColsBeat();
        int ini = dodecagraphone.model.mxl.Partitura.inici(cap[0], temps, temps * allPurposeScore.getBaseNBeatsMeasure());
        return RepeatPlan.de(allPurposeScore.getChangeMap(), barres, ini, fi);
    }

    /**
     * Expandeix el buffer si {@code col} cau a l'última pàgina. La mida nova és
     * {@code max(col, lastColWritten) + 2 pàgines}. Es dimensiona amb
     * {@code lastColWritten} i no amb {@code stopCol}, que ara està
     * deliberadament desactualitzat mentre s'edita.
     *
     * @param col [CA] columna que ha de quedar dins del buffer / [EN] column that must fit in the buffer
     */
    private void expandBufferIfNeeded(int col) {
        int colsPerPage = allPurposeScore.getFixedColsPerPage();
        if (col + colsPerPage < allPurposeScore.getNColsBuffer()) return;
        int newNCols = Math.max(col, allPurposeScore.getLastColWritten()) + 2 * colsPerPage;
        allPurposeScore.resizeOffscreen(newNCols);
        myChordSymbolLine.resizeOffscreen(newNCols);
        myLyrics.resizeOffscreen(newNCols);
    }

    /**
     * [CA] Obre un fitxer. Si la interfície està en un mode temporal (piano obert perquè hi havia
     * notes fora del rang del glock), abans la torna al mode del {@code config.properties}.
     * <p>
     * [EN] Opens a file. If the interface is in a temporary mode (piano, opened because there were
     * notes outside the glockenspiel range), it first returns to the {@code config.properties} mode.
     */
    public void loadScore(String fitxer) {
        loadScore(fitxer, false);
    }

    /**
     * [CA] Obre un fitxer conservant el mode actual (el crida {@code MyMain.reiniciaInterficie}
     * després de passar al mode piano).
     * <p>
     * [EN] Opens a file keeping the current mode (called by {@code MyMain.reiniciaInterficie}
     * after switching to piano mode).
     */
    public void loadScoreKeepingMode(String fitxer) {
        loadScore(fitxer, true);
    }

    private void loadScore(String fitxer, boolean keepMode) {
//        this.newScore();
//        if ("".equals(fitxer)) fitxer = JOptionPane.showInputDialog("Fitxer?", "prova.mid");
        if ("".equals(fitxer)) {
            fitxer = MyDialogs.seleccionaFitxerLectura(null, "prova.mid");
        }
        if (fitxer == null || "".equals(fitxer)) {
            this.updateTextOfButtons();
            return;
        }
        File file = new File(fitxer);
        if (!file.exists()) {
            JOptionPane.showMessageDialog(null, I18n.f("MyController.file.notfound", fitxer));
            this.updateTextOfButtons();
            return;
        }
        boolean obrible = FitxerPartitura.esPartitura(fitxer);
        if (obrible && !keepMode && ToneRange.isModeOverridden()) {
            // Mode temporal (piano): el següent Obre torna a la configuració del config.
            final String f = fitxer;
            dodecagraphone.ui.MyMain.reiniciaInterficie(ToneRange.getConfiguredMetallophone(),
                    c -> c.loadScore(f));
            return;
        }
        // Es llegeix sencer ABANS de tocar res: si el fitxer està malament, la partitura que hi
        // havia oberta es queda com estava.
        FitxerPartitura fp = null;
        if (obrible) {
            try {
                fp = FitxerPartitura.obre(file, Settings.getnColsQuarter(), Settings.getDefaultVelocity());
            } catch (IOException | InvalidMidiDataException e) {
                MyDialogs.mostraError(I18n.f("midi.error.invalidFile", fitxer), I18n.t("MyController.dialog.error.title"));
            }
        }
        if (fp != null) {
            this.currentMidiFile = fitxer;
            this.stop();
            this.buttons.stopPlayButton();
            this.buttons.resetFitAnacrusisButton();
            this.exercisesOn = false;
            this.buttons.updateCurrentExerciseButton("");
            this.updateTextOfButtons();
            allPurposeScore.resetAllPurposeScore();
            this.myLyrics.clear();
            this.mixer = new MyMixer(this);
            // Reset compàs i compassos per pantalla per defecte: si el MIDI no té
            // l'entrada al changeMap, s'usa el valor correcte en lloc del de la
            // partitura anterior (p. ex. ¾ persistiria en carregar un 4/4 sense marca).
            this.allPurposeScore.timeSignature2Params("4/4");
            Settings.setnMeasuresCam(4);
            int estimatedCols = lastColOf(fp.columnes);
            allPurposeScore.setNColsBuffer(computeInitialBufferSize(Math.max(0, estimatedCols)));
            allPurposeScore.readMidiScore(fp.columnes);
            int outOfRange = allPurposeScore.getOutOfRangeCount();
            if (outOfRange > 0) {
                if (ToneRange.isMetallophone()) {
                    // Notes fora del rang del glock: es pot obrir amb la configuració de piano,
                    // només per a aquesta partitura (el config.properties no es toca).
                    int r = JOptionPane.showConfirmDialog(null,
                            I18n.f("load.outOfRange.pianoQuestion", outOfRange),
                            I18n.t("load.outOfRange.title"),
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE);
                    if (r == JOptionPane.YES_OPTION) {
                        final String f = fitxer;
                        dodecagraphone.ui.MyMain.reiniciaInterficie(false, c -> c.loadScoreKeepingMode(f));
                        return;
                    }
                } else {
                    JOptionPane.showMessageDialog(null, I18n.f("load.outOfRange.warning", outOfRange),
                            I18n.t("load.outOfRange.title"),
                            JOptionPane.WARNING_MESSAGE);
                }
            }
            resetDrumsMode();
            resetTremolo();
            for (MyTrack t : this.mixer.getTracks()) {
                if (!t.isDeleted()) t.setAudible(true);
            }
            // Aplica nBeatsMeasure del changeMap abans de calcular stopCol:
            // readMidiScore omple el changeMap però no crida applyChangesAt, de manera
            // que numBeatsMeasure encara té el valor del reset (binari per defecte).
            // Sense aquesta correcció, updateStopMarker calcula stopCol amb el compàs
            // incorrecte i la doble barra de final apareix desplaçada en ritme ternari.
            // Sincronitza numBeatsMeasure amb el compàs del fitxer perquè tant
            // freezeBaseTimingParams com updateStopMarker usin el valor correcte.
            // IMPORTANT: en fitxers MIDI estàndard amb anacrusa, el 0x58 pot caure a
            // tsCol > 0 (no al col 0). En tal cas getEffectiveChange(0) retorna nBeatsMeasure=null.
            // Fallback: busca el primer SC del changeMap amb dades de compàs.
            MyGridScore.ScoreChange sc0bm = allPurposeScore.getEffectiveChange(0);
            if (sc0bm == null || (sc0bm.nBeatsMeasure == null && sc0bm.beatFigure == null)) {
                for (MyGridScore.ScoreChange sc : allPurposeScore.getChangeMap().values()) {
                    if (sc.nBeatsMeasure != null || sc.beatFigure != null) { sc0bm = sc; break; }
                }
            }
            if (sc0bm != null) {
                if (sc0bm.nBeatsMeasure != null) allPurposeScore.setNumBeatsMeasure(sc0bm.nBeatsMeasure);
                if (sc0bm.beatFigure    != null) allPurposeScore.setBeatFigure(sc0bm.beatFigure);
            }
            // Llegeix nMeasuresCam del CHANGEMAP SC col 0 (format nou, guardat per newScore/save).
            // El text event legacy "nMeasuresCam=N" (format antic) s'ignora perquè podia
            // contenir valors incorrectes de sessions anteriors.
            // Si el fitxer no té nMeasuresCam al CHANGEMAP, s'usa el defecte (4).
            {
                int nmc = Settings.DEFAULT_NMEASURES_CAM;
                MyGridScore.ScoreChange sc0nmc = allPurposeScore.getChangeMap().get(0);
                if (sc0nmc != null && sc0nmc.nMeasuresCam != null) {
                    nmc = sc0nmc.nMeasuresCam;
                }
                Settings.setnMeasuresCam(nmc);
            }
            // ORDRE IMPORTANT: freezeBaseTimingParams primer perquè actualitza
            // Settings.nBeatsMeasure i getnColsCam(); updateStopMarker ho necessita
            // per calcular minStopCol correctament (evita usar 4/4 en scores ternaris).
            allPurposeScore.freezeBaseTimingParams();
            allPurposeScore.updateStopMarker();
            // Assegura que el changeMap té el tempo inicial del fitxer al col 0.
            // analyzeMidiHeader (dins readMidiScore) ja ha fixat MyTempo al tempo MIDI.
            // Si no hi ha cap entrada de tempo al col 0, n'afegim una implícita perquè
            // applyChangesAt (cridat des d'updateTextOfButtons) no caigui al DEFAULT_TEMPO.
            int midiTempo = MyTempo.getTempo();
            MyGridScore.ScoreChange sc0fix = allPurposeScore.getChangeMap().get(0);
            if (sc0fix == null) {
                sc0fix = new MyGridScore.ScoreChange();
                allPurposeScore.setScoreChange(0, sc0fix);
            }
            if (sc0fix.tempo == null) {
                sc0fix.tempo = midiTempo;
            }
            MyTempo.setTempo(sc0fix.tempo);
            // Aplica fitAnacrusis desat al MIDI (sincronitza Settings i el botó).
            this.buttons.setFitAnacrusisButton(this.allPurposeScore.isFitAnacrusisScore());
            this.allPurposeScore.initOffscreen();
            this.myChordSymbolLine.initOffscreen();
            // Sincronitza el track de visualització de lletres al primer que en té.
            // clear() ha resetejat displayTrackId=0; sense aquesta crida les lletres
            // carregades sota un altre trackId no es dibuixarien.
            this.myLyrics.syncDisplayTrackId();
            this.myLyrics.initOffscreen();
            this.cam.reset();
            this.statusLine.setText(scoreStatusText());
            Settings.setTipsVisible(true);
            this.updateTextOfButtons();
            this.buttons.hideTip();
            MyNewPanel panel = getUi() != null ? getUi().getPanel() : null;
            if (panel != null) {
                MyNewPanel.setRepintaWasCalled(true);
                this.setNeedsDrawing(true);
                panel.paintImmediately(0, 0, panel.getWidth(), panel.getHeight());
            }
            if (fp.arrodonides > 0) {
                MyDialogs.mostraMissatge(I18n.f("load.mxl.rounded", fp.arrodonides), I18n.t("load.mxl.title"));
            }
            if (!fp.irregulars.isEmpty()) {
                MyDialogs.mostraMissatge(I18n.f("load.mxl.irregular", String.join(", ", fp.irregulars)),
                        I18n.t("load.mxl.title"));
            }
        } else {
            this.updateTextOfButtons();
        }
    }

    /**
     * [CA] Botó Nova: deixa la partitura en blanc i torna el mesclador al valor
     * inicial ({@link #setDefaultTrack()}: pista d'acords, «Track 1» amb
     * l'instrument per defecte i bateria). Com que això canvia coses que ja
     * s'havien dibuixat, després refà el que en depèn: el botó de percussió, el
     * mesclador i el text d'instrument i volum.
     * <p>
     * [EN] New button: leaves the score blank and returns the mixer to its
     * initial state ({@link #setDefaultTrack()}: chord track, "Track 1" with the
     * default instrument, and drums). Since that changes things that had already
     * been drawn, it then refreshes what depends on it: the drums button, the
     * mixer and the instrument and volume text.
     */
    private void newScore() {
        allPurposeScore.resetAllPurposeScore(); //new MyAllPurposeScore(this);
        this.allPurposeScore.clearScore();  // buida notes, acords i missatges
        Settings.setHasAnacrusis(false);
        this.buttons.resetFitAnacrusisButton();
        this.myLyrics.clear();
        this.stop();
        this.buttons.stopPlayButton();
        this.exercisesOn = false;
        this.buttons.updateCurrentExerciseButton("");
        Settings.setnMeasuresCam(4);
        // Restaura el compàs per defecte (4/4) i recalcula nColsBeat
        this.allPurposeScore.timeSignature2Params("4/4");
        // Marques per defecte a la columna 0 (tempo, tonalitat i compàs)
        MyGridScore.ScoreChange defaultMarks = new MyGridScore.ScoreChange();
        defaultMarks.tempo        = Settings.getDefaultTempo();
        defaultMarks.midiKey      = ToneRange.getDefaultKey();
        defaultMarks.scaleMode    = 'M'; // per defecte Major
        defaultMarks.nBeatsMeasure = allPurposeScore.getNumBeatsMeasure();
        defaultMarks.beatFigure    = allPurposeScore.getBeatFigure();
        defaultMarks.nMeasuresCam  = Settings.getnMeasuresCam();
        this.allPurposeScore.setScoreChange(0, defaultMarks);
        MyTempo.setTempo(Settings.getDefaultTempo());
        allPurposeScore.freezeBaseTimingParams();
        allPurposeScore.setNColsBuffer(computeInitialBufferSize(0));
        // allPurposeScore.resetAllPurposeScore();
        //this.myChordSymbolLine.setScore(allPurposeScore);
        //this.cam.setScore(allPurposeScore);
        //this.cam.setSymbolLine(myChordSymbolLine);
        this.cam.reset();
        allPurposeScore.updateStopMarker();
        this.statusLine.setText(scoreStatusText());
        Settings.setTipsVisible(true);
        this.buttons.setToggleButtonsToProgramValues();
        this.currentMidiFile = "";
        resetDrumsMode();
        resetTremolo();
        this.setDefaultTrack();
        // L'estat visible depèn del mesclador nou: el botó de percussió, el
        // text d'instrument i volum, i la finestra del mesclador. Sense això
        // es veien els del fitxer anterior fins que passava alguna altra cosa.
        this.buttons.setDrumsButton(false);
        this.mixer.refreshMixer();
        this.updateTextOfButtons();
        this.allPurposeScore.initOffscreen();
        this.myChordSymbolLine.initOffscreen();
        this.myLyrics.initOffscreen();

        this.allPurposeScore.getChoice().setNoneChoice();
        deactivateSelectingMode();
    }

    public void clearScore() {
        this.allPurposeScore.clearScore();   // també crida clearChangeMap() internament
        this.allPurposeScore.clearChangeMap(); // crida explícita addicional per garantia
        this.myLyrics.clear();
        this.getStatusLine().clear();
        this.buttons.resetButtons(Settings.getFirstColControl(), Settings.getControlFirstRow(), Settings.getnColsControl(), Settings.getnRowsControl());
        this.allPurposeScore.setUseScreenKeyboardRight(false);
        this.setScreenKeyboardRight(this.allPurposeScore.isUseScreenKeyboardRight());
        ToneRange.setMovileDo(false);
        this.allPurposeScore.setShowNoteNames(true);
        this.setStrips(true); // penta
        this.allPurposeScore.getChoice().setNoneChoice();
//        this.allPurposeScore.setMidiKey(Settings.getDefaultKey());
//        this.updateTextOfButtons();
        this.needsSaving = false;
//        Settings.setnMeasuresCam(Settings.DEFAULT_NMEASURES_CAM);
//        String timeSignature = "4/4";
//        this.allPurposeScore.timeSignature2Params(timeSignature);
    }

    public void setConfigProperties() {
        // NOTE: Settings that have no UI control (tipsVisible, screenWidthRatio,
        // screenHeightRatio, ui.language, nColsQuarter) are intentionally NOT saved here.
        // The user sets them by editing config.properties while the app is closed.
        // Saving them here would overwrite manual edits made between runs.
        AppConfig.get().set("autoCorrect", "" + Settings.isAutoCorrect());
        AppConfig.get().set("nColsScore", "" + Settings.getnColsScore());
        // El mode que es desa és el del config, no l'actual: si s'ha obert una partitura
        // amb la configuració de piano només per a ella (mode temporal), no es desa.
        boolean configMetal = ToneRange.getConfiguredMetallophone();
        AppConfig.get().set("isMetallophone", "" + configMetal);
        if (configMetal) {
            AppConfig.get().set("lowestMidi", "" + ToneRange.DEFAULT_LOWEST_MIDI);
            AppConfig.get().set("highestMidi", "" + ToneRange.DEFAULT_HIGHEST_MIDI);
        } else {
            AppConfig.get().set("lowestMidi", "" + ToneRange.getLowestMidi());
            AppConfig.get().set("highestMidi", "" + ToneRange.getHighestMidi());
            AppConfig.get().set("leadInstrument", "" + SoundWithMidi.getLeadInstrument());
            AppConfig.get().set("chordInstrument", "" + SoundWithMidi.getChordInstrument());
        }
        AppConfig.get().set(MyDialogs.CONFIG_KEY_LAST_DIR, MyDialogs.lastDirectory.getAbsolutePath());
        AppConfig.get().set(MyDialogs.CONFIG_KEY_LAST_DIR_SVG, MyDialogs.lastDirectorySvg.getAbsolutePath());
        AppConfig.get().set(MyDialogs.CONFIG_KEY_LAST_DIR_PDF, MyDialogs.lastDirectoryPdf.getAbsolutePath());
    }

    public boolean onExitCheckNSave() {
        if (this.needsSaving) {
            int resposta = JOptionPane.showConfirmDialog(
                    null,
                    I18n.t("MyController.exit.unsaved.message"),
                    I18n.t("MyController.exit.unsaved.title"),
                    JOptionPane.YES_NO_CANCEL_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );

            if (resposta == JOptionPane.CANCEL_OPTION || resposta == JOptionPane.CLOSED_OPTION) {
                return false; // L’usuari ha cancel·lat
            } else if (resposta == JOptionPane.YES_OPTION) {
                this.saveScore("");
            }
        }

        this.setConfigProperties();

        try {
            AppConfig.get().save();
        } catch (IOException ex) {
            MyDialogs.mostraError(I18n.t("MyController.config.save.error"), I18n.t("MyController.dialog.error.title"));
        }

        return true;
    }

    /** Inicialitza el track per a la família d'exercicis donada.
     *  Per a EarTraining i Jazz força l'instrument a piano (0);
     *  per a DoDeReBuExercises usa l'instrument de la configuració (glock). */
    private void initExerciseFamilyTrack(String familyName) {
        this.setDefaultTrack();
        if ("EarTraining".equals(familyName) || "Jazz".equals(familyName)) {
            dodecagraphone.model.mixer.MyTrack leadTrack = this.mixer.getCurrentTrack();
            if (leadTrack != null) {
                int chan = leadTrack.getCurrentChannel();
                SoundWithMidi.assignInstToChannel(chan, 0);
                SoundWithMidi.runProgramChange(chan, 0);
                int offset = InstrumentRange.calcDisplayOffset(0, ToneRange.getLowestMidi(), ToneRange.getHighestMidi());
                leadTrack.setDisplayOffset(offset);
            }
        }
    }

    private void nextExercise() {
        if (!this.exercisesOn) {
            this.exerciseListName = MyDialogs.seleccionaOpcio(I18n.t("MyController.exercise.selectFamily.prompt"), I18n.t("MyController.exercise.selectFamily.title"), getExerciseListNames(), 0);
            if (exerciseListName == null || exerciseListName.isEmpty()) {
                this.buttons.onButtonRelesased(this.getButtons().getId_NextExerciseButton());
                return;
            }
            this.exerciseList = new MyExerciseList(exerciseListName, this);
            this.exercisesOn = true;
            this.initExerciseFamilyTrack(exerciseListName);
//            this.mixer = new MyMixer(this);
//            MyTrack track = new MyTrack(0, "Track 1");
//            track.afegirCanal(0);
//            track.setCurrentChannel(0);
//            SoundWithMidi.assignInstToChannel(0, 0); // GranPiano per defecte
//            this.mixer.addTrack(0, track, true, true);
//            this.mixer.addTrack(1, new MyTrack(1, "ChordBackground"), false, true);
//            this.mixer.setCurrentTrack(0);
        }
        this.stop();
        this.buttons.stopPlayButton();
        this.allPurposeScore = this.exerciseList.next();
//        this.myChordSymbolLine.setScore(allPurposeScore);
//        this.cam.setScore(allPurposeScore);
//        this.cam.setSymbolLine(myChordSymbolLine);
        this.cam.reset();
        this.showExerciseList();
        this.updateTextOfButtons();
        this.buttons.onButtonRelesased(this.getButtons().getId_NextExerciseButton());
        this.statusLine.setText(allPurposeScore.getLabel() + ": " + allPurposeScore.getDescription());
    }

    private void prevExercise() {
        if (!this.exercisesOn) {
            this.exerciseListName = MyDialogs.seleccionaOpcio(I18n.t("MyController.exercise.selectPackage.prompt"), I18n.t("MyController.exercise.selectPackage.title"), getExerciseListNames(), 0);
            if (exerciseListName == null || exerciseListName.isEmpty()) {
                this.buttons.onButtonRelesased(this.getButtons().getId_PrevExerciseButton());
                return;
            }
            this.exerciseList = new MyExerciseList(exerciseListName, this);
            this.exercisesOn = true;
            this.initExerciseFamilyTrack(exerciseListName);
//            this.mixer = new MyMixer(this);
//            MyTrack track = new MyTrack(0, "Track 1");
//            track.afegirCanal(0);
//            track.setCurrentChannel(0);
//            SoundWithMidi.assignInstToChannel(0, 0); // GranPiano per defecte
//            this.mixer.addTrack(0, track, true, true);
//            this.mixer.addTrack(1, new MyTrack(1, "ChordBackground"), false, true);
//            this.mixer.setCurrentTrack(0);
        }
        this.stop();
        this.buttons.stopPlayButton();
        this.allPurposeScore = this.exerciseList.previous();
//        this.myChordSymbolLine.setScore(allPurposeScore);
//        this.cam.setScore(allPurposeScore);
//        this.cam.setSymbolLine(myChordSymbolLine);
        this.cam.reset();
        this.showExerciseList();
        this.updateTextOfButtons();
        this.buttons.onButtonRelesased(this.getButtons().getId_PrevExerciseButton());
        this.statusLine.setText(allPurposeScore.getLabel() + ": " + allPurposeScore.getDescription());
    }

    private void resetExercise() {
        this.stop();
        this.buttons.stopPlayButton();
        this.exerciseList.resetCurrentExercise();
        this.myChordSymbolLine.initOffscreen();
        this.myLyrics.initOffscreen();
        this.cam.reset();
        this.updateTextOfButtons();
        this.buttons.onButtonRelesased(this.getButtons().getId_RestartExerciseButton());
        this.statusLine.setText(allPurposeScore.getLabel() + ": " + allPurposeScore.getDescription());
    }

    private int getRandKey() {
        String key;
        if (this.allPurposeScore.getScaleMode() == 'M') {
            key = MyKeyCircles.randM();
        } else if (this.allPurposeScore.getScaleMode() == 'm') {
            key = MyKeyCircles.randm();
        } else {
            key = "Do";
        }
        int midi = ToneRange.getMidi(key);
        // this.allPurposeScore.setMidiKey(midi);
        return midi;
    }

    // =========================================================================
    // Column insert / delete (Ctrl+I / Ctrl+D)
    // =========================================================================

    /** Inserts an empty column at col, extending notes that span the point. */

    /** Inserts a truly empty column at col without extending spanning notes (used in undo-of-delete). */

    /** Deletes the column at col, shifting all content left. */

    /** Invoked by Ctrl+I: asks how many, then waits for a column click. */
    public void handleInsertColumn() {
        int n = showColumnCountDialog("insert");
        if (n <= 0) return;
        startPendingColumnOp("insert", n);
    }

    /** Invoked by Ctrl+D: asks how many, then waits for a column click. */
    public void handleDeleteColumn() {
        int n = showColumnCountDialog("delete");
        if (n <= 0) return;
        startPendingColumnOp("delete", n);
    }

    private int showColumnCountDialog(String op) {
        String title   = I18n.t("column." + op + ".dialog.title");
        String message = I18n.t("column." + op + ".dialog.message");
        javax.swing.JSpinner spinner = new javax.swing.JSpinner(
            new javax.swing.SpinnerNumberModel(1, 1, 999, 1));
        Object[] content = {message, spinner};
        int result = JOptionPane.showConfirmDialog(this.getUi(), content, title,
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return 0;
        return (Integer) spinner.getValue();
    }

    public boolean isPendingColumnOp() { return pendingColumnOp != null; }

    public void cancelPendingColumnOp() {
        pendingColumnOp = null;
        if (pendingColumnDialog != null) {
            pendingColumnDialog.dispose();
            pendingColumnDialog = null;
        }
    }

    public int getEditingColPublic() { return getEditingCol(); }

    public void executePendingColumnOpAt(int col) {
        if (pendingColumnOp == null) return;
        String op = pendingColumnOp;
        int n = pendingColumnN;
        cancelPendingColumnOp();
        if ("insert".equals(op)) {
            insertNColumnsAt(col, n);
            afegirEvent(new ColumnEvent(this, col, n));
        } else {
            List<ColumnEvent.ColSnapshot> snaps = buildColumnSnapshots(col, n);
            deleteNColumnsAt(col, n);
            afegirEvent(new ColumnEvent(this, col, n, snaps));
        }
        allPurposeScore.drawFullGridinOffscreen();
        redrawChordLine();
        myLyrics.setNeedsDrawing(true);
        myLyrics.drawFullLyricsInOffscreen();
        if (this.getUi() != null && this.getUi().getPanel() != null) {
            this.getUi().getPanel().repinta(true);
        }
    }

    private void startPendingColumnOp(String op, int n) {
        if (pendingChange != null) return;
        cancelPendingColumnOp();
        pendingColumnOp = op;
        pendingColumnN  = n;
        String title   = I18n.t("column." + op + ".dialog.title");
        String message = I18n.t("column." + op + ".dialog.click");
        javax.swing.JDialog dlg = new javax.swing.JDialog(this.getUi(), title, false);
        dlg.setDefaultCloseOperation(javax.swing.JDialog.DISPOSE_ON_CLOSE);
        dlg.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent e) {
                pendingColumnOp = null;
                pendingColumnDialog = null;
            }
        });
        javax.swing.JLabel label = new javax.swing.JLabel(message, javax.swing.SwingConstants.CENTER);
        label.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 24, 8, 24));
        javax.swing.JButton btnPlaybar = new javax.swing.JButton(I18n.t("column.op.atPlaybar"));
        btnPlaybar.addActionListener(ev -> executePendingColumnOpAt(getEditingCol()));
        javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.BorderLayout(0, 8));
        panel.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 24, 16, 24));
        panel.add(label, java.awt.BorderLayout.CENTER);
        panel.add(btnPlaybar, java.awt.BorderLayout.SOUTH);
        dlg.add(panel);
        dlg.getRootPane().setDefaultButton(btnPlaybar);
        dlg.pack();
        dlg.setLocationRelativeTo(this.getUi());
        dlg.setVisible(true);
        pendingColumnDialog = dlg;
        drawFull(true);
    }

    /** Inserts n columns at col, extending notes that span the insertion point. */
    public void insertNColumnsAt(int col, int n) {
        allPurposeScore.insertColumns(col, n, true);
        getMyLyrics().shiftSegmentsFrom(col, n);
        fixBarlinePhasesAfterInsert(col, n);
    }

    /**
     * Després d'inserir N columnes a col, afegeix un ScoreChange a col+n que
     * reinicia el comptador de barres al punt de fase que tenia col originalment.
     * Això evita que les barres de compàs es desplacin cap a posicions incorrectes.
     */
    private void fixBarlinePhasesAfterInsert(int col, int n) {
        // Computa la fase (beatInMeasure, colInBeat) que tenia 'col' just ABANS
        // de la inserció. Entrées < col no s'han desplaçat; les >= col estan a >= col+n.
        int curNColsBeat     = (allPurposeScore.getBaseNColsBeat()    > 0)
                ? allPurposeScore.getBaseNColsBeat()    : Settings.getnColsBeat();
        int curNBeatsMeasure = (allPurposeScore.getBaseNBeatsMeasure() > 0)
                ? allPurposeScore.getBaseNBeatsMeasure() : allPurposeScore.getNumBeatsMeasure();
        int colInBeat = 0;
        int beatInMeasure = 0;
        for (int c = 0; c <= col; c++) {
            MyGridScore.ScoreChange sc = allPurposeScore.getChangeMap().get(c);
            if (sc != null) {
                boolean hasMeterChange = (sc.nColsBeat != null || sc.nBeatsMeasure != null
                                          || sc.nColsQuarter != null);
                if (sc.nColsBeat     != null) curNColsBeat     = sc.nColsBeat;
                if (sc.nBeatsMeasure != null) curNBeatsMeasure = sc.nBeatsMeasure;
                if (hasMeterChange) {
                    // Canvi explícit de compàs: el comptador sempre comença a (0,0)
                    colInBeat     = 0;
                    beatInMeasure = 0;
                } else if (sc.colInBeatPhase != null || sc.measurePhase != null) {
                    // SC de fase pura: usa la fase guardada
                    colInBeat     = (sc.colInBeatPhase != null) ? sc.colInBeatPhase : 0;
                    beatInMeasure = (sc.measurePhase   != null) ? sc.measurePhase   : 0;
                }
                // Un SC de tempo, tonalitat o volum no toca el comptador de compàs.
            }
            if (c < col) {
                colInBeat++;
                if (colInBeat >= curNColsBeat) {
                    colInBeat = 0;
                    beatInMeasure++;
                    if (beatInMeasure >= curNBeatsMeasure) beatInMeasure = 0;
                }
            }
        }
        if (curNColsBeat <= 0 || curNBeatsMeasure <= 0) return;

        // Col=0 especial: la chord line sempre dibuixa una marca de fallback a col=0
        // usant el SC que hi hagi (o els defaults si no n'hi ha). La inserció ha
        // desplaçat el SC original de col=0 fins a col+n → duplicat visual. Ho resolem:
        // restaurem el SC original a col=0 i netegem col+n.
        // A més, per a col=0 NO afegim SC de fase a col+n: el comptador natural
        // col·loca les barres des de col=0 (cada colsPerMeasure), que és exactament
        // el que vol l'usuari quan insereix a l'inici de la partitura.
        if (col == 0) {
            MyGridScore.ScoreChange sc0 = allPurposeScore.getChangeMap().get(n);
            if (sc0 != null) {
                allPurposeScore.setScoreChange(0, sc0);
                allPurposeScore.getChangeMap().remove(n);
            }
            return; // barres naturals des de col=0: no cal cap SC addicional
        }

        // Col > 0: l'avanç natural ja posa col+n a la fase (colInBeat+1, beatInMeasure),
        // que és la correcta per al contingut desplaçat. No cal afegir cap SC de fase:
        // qualsevol SC d'aquest tipus (colInBeatPhase) causaria que un beat aparegués
        // amb una columna de més (si col era inici de beat) o que l'origen del compàs
        // es desplacés (si calia suprimir el beat spurious). L'únic artefacte és que
        // l'última sub-columna del beat anterior a col+n passa a ser la primera del beat
        // següent, però és 1/nColsBeat de beat (en general 1/8 de beat) i poc perceptible.
        //
        // NOTA: si a col+n ja hi ha un SC de canvi de compàs (nColsBeat/nBeatsMeasure),
        // aquest SC ha quedat desplaçat des de col per la inserció i és correcte tal qual;
        // el seu camp colInBeatPhase (si en tenia d'una correcció anterior) queda obsolet
        // però és inert perquè el canvi de compàs reinicia la fase a (0,0) per davant.
    }

    /** Inserts n truly empty columns at col (used in undo-of-delete). */
    public void insertNEmptyColumnsAt(int col, int n) {
        allPurposeScore.insertColumns(col, n, false);
        getMyLyrics().shiftSegmentsFrom(col, n);
    }

    /** Deletes n columns starting at col. */
    public void deleteNColumnsAt(int col, int n) {
        allPurposeScore.deleteColumns(col, n);
        getMyLyrics().deleteSegments(col, n);
    }

    /** Captures snapshots of n consecutive columns starting at col. */
    public List<ColumnEvent.ColSnapshot> buildColumnSnapshots(int col, int n) {
        List<ColumnEvent.ColSnapshot> snaps = new ArrayList<>();
        for (int i = 0; i < n; i++) snaps.add(buildColumnSnapshot(col + i));
        MyGridScore.ScoreChange seg = allPurposeScore.getChangeMap().get(col + n);
        if (seg != null && n > 0) snaps.get(n - 1).repeatsAfter.addAll(seg.repeats);
        return snaps;
    }

    /** Captures a snapshot of column col before it is deleted. */
    public ColumnEvent.ColSnapshot buildColumnSnapshot(int col) {
        ColumnEvent.ColSnapshot snap = new ColumnEvent.ColSnapshot();
        int nKeys = allPurposeScore.getnKeys();
        for (int row = 0; row < nKeys; row++) {
            MyGridSquare sq = allPurposeScore.getGridSquare(row, col);
            if (sq != null && !sq.getPoliNotes().isEmpty()) {
                List<int[]> notes = new ArrayList<>();
                for (MyGridSquare.SubSquare ss : sq.getPoliNotes()) {
                    notes.add(new int[]{
                        ss.getChannel(), ss.getTrack(), ss.getVelocity(),
                        ss.isStoredVisible() ? 1 : 0,
                        ss.isStoredMuted()   ? 1 : 0,
                        ss.isLinked()        ? 1 : 0,
                        ss.isDotted()        ? 1 : 0
                    });
                }
                snap.gridRows.put(row, notes);
            }
        }
        snap.chord   = allPurposeScore.getChordSimbolLine().get(col);
        snap.bgChord = allPurposeScore.getChordLine().get(col);
        snap.change  = allPurposeScore.getChangeMap().get(col);
        snap.message = allPurposeScore.getMessages().get(col);
        snap.midiMsg = allPurposeScore.getMidiMessages().get(col);
        for (List<MyLyrics.LyricSegment> segs : getMyLyrics().getLyricsByTrack().values()) {
            for (MyLyrics.LyricSegment seg : segs) {
                if (seg.col == col) snap.lyricSegments.add(seg);
            }
        }
        return snap;
    }

    /** Restores column data from a snapshot (called after insertEmptyColumnAt in undo-of-delete). */
    public void restoreColumnAt(int col, ColumnEvent.ColSnapshot snapshot) {
        for (Map.Entry<Integer, List<int[]>> entry : snapshot.gridRows.entrySet()) {
            int scoreRow = entry.getKey();
            for (int[] info : entry.getValue()) {
                allPurposeScore.addNoteToSquare(scoreRow, col, 1, Settings.getnRowsSquare(),
                    (MyComponent) allPurposeScore, this, allPurposeScore, getCam(),
                    info[0], info[1], info[2], info[3]==1, info[4]==1, info[5]==1, info[6]==1);
            }
        }
        if (snapshot.chord   != null) allPurposeScore.placeChordSymbol(snapshot.chord, col);
        if (snapshot.bgChord != null) allPurposeScore.getChordLine().put(col, snapshot.bgChord);
        if (snapshot.change  != null) allPurposeScore.setScoreChange(col, snapshot.change);
        if (snapshot.message != null) allPurposeScore.getMessages().put(col, snapshot.message);
        if (snapshot.midiMsg != null) allPurposeScore.getMidiMessages().put(col, snapshot.midiMsg);
        Map<Integer, List<MyLyrics.LyricSegment>> byTrack = getMyLyrics().getLyricsByTrack();
        for (MyLyrics.LyricSegment seg : snapshot.lyricSegments) {
            byTrack.computeIfAbsent(seg.track, k -> new ArrayList<>()).add(seg);
        }
    }
}
