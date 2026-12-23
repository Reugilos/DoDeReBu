/*
 * PolyForm Noncommercial License 1.0.0
 * Copyright (c) 2024-2026 Pau Bofill. Powered by Claude AI.
 * Full license / Llicència completa: LICENSE (project root / arrel del projecte)
 */
package dodecagraphone.model.component;

import dodecagraphone.MyController;
import dodecagraphone.model.InstrumentRange;
import dodecagraphone.model.ToneRange;
import dodecagraphone.model.chord.Chord;
import dodecagraphone.model.chord.ChordProgression;
import dodecagraphone.model.chord.DiatonicChordProgression;
import dodecagraphone.model.chord.Triad;
import dodecagraphone.model.mixer.MyMixer;
import dodecagraphone.model.mixer.MyTrack;
import dodecagraphone.model.sound.SoundWithMidi;
import dodecagraphone.note.MyNote;
import dodecagraphone.ui.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sound.midi.MidiMessage;

/**
 * [CA] Subclasse de {@link MyGridScore} especialitzada en la col·locació
 * d'elements musicals (notes, acords, patrons) per a exercicis de reproduc
 * ció i endevinament. Les notes es col·loquen a {@code currentWriteCol}, que
 * s'actualitza automàticament. El mètode {@code updateStopMarker()} recalcula
 * la durada de l'últim acord del {@code chordSymbolLine} fins a {@code endOfScore}
 * (= final de l'última nota, no del compàs) i valida {@code stopMarkerValid},
 * excepte si la partitura és buida, que aleshores el deixa fals.
 * Es crida <b>només en reproduir i en desar</b>, més la inicialització: durant
 * l'edició la doble barra ha de quedar quieta.
 * <p>
 * [EN] Subclass of {@link MyGridScore} specialised in placing musical
 * elements (notes, chords, patterns) for playing and guessing exercises.
 * Notes are placed at {@code currentWriteCol}, which is updated automatically.
 * The method {@code updateStopMarker()} recomputes the duration of the last
 * chord in {@code chordSymbolLine} up to {@code endOfScore} (= end of the last
 * note, not of the measure) and validates {@code stopMarkerValid}, unless the
 * score is empty, in which case it leaves it false. It is called
 * <b>only on playback and on save</b>, plus initialisation: while editing, the
 * double bar must stay put.
 *
 * @author Pau Bofill
 * @author Claude IA
 * @version 5.0
 */
public class MyPatternScore extends MyGridScore {

    /**
     * The column of the score where the next elements will be placed.
     */
    private int currentWriteCol;
    /**
     * A mark can be set on the desired column and the currentWriteCol can be
     * moved back to the mark.
     */
    private int lastColWritten;
    /** Column at which playback stops (end of the measure that contains endOfScore). */
    private int stopCol = 0;
    private int mark;
    /**
     * For guessing exercises, messages are placed with a certain delay, so as
     * to prevent spoilers.
     */
    public static int MESSAGE_DELAY = 4;
    /**
     * Number of columns of a measure.
     */
    public static int ONE_BAR;
    /**
     * Half the previous.
     */
    public static int HALF_BAR;
    /**
     * Number of columns of a beat.
     */
    public static int ONE_BEAT;
    /**
     * Half the previous.
     */
    public static int HALF_BEAT;

    /**
     * Constructor.
     *
     * @param contr [CA] controlador principal / [EN] main controller
     */
    public MyPatternScore(MyController contr) {
        super(Settings.getScoreFirstCol(), Settings.getScoreFirstRow(), Settings.getnColsScore(), Settings.getnRowsScore(), contr.getCam(), contr, contr.getCam(), Settings.getnKeysKeyboard());
        currentWriteCol = 0;
        lastColWritten = 0;
        mark = -1;
        ONE_BAR = super.getNumBeatsMeasure() * Settings.getnColsBeat();
        HALF_BAR = (int) (ONE_BAR / 2.0);
        ONE_BEAT = Settings.getnColsBeat();
        HALF_BEAT = (int) (ONE_BEAT / 2.0);
    }

    /**
     * [CA] Avança {@code currentWriteCol} en {@code ncols} columnes sense
     * col·locar cap nota.
     * <p>
     * [EN] Advances {@code currentWriteCol} by {@code ncols} columns without
     * placing anything.
     *
     * @param ncols [CA] nombre de columnes a avançar / [EN] number of columns to advance
     */
    public void skipCols(int ncols) {
        this.currentWriteCol += ncols;
        if (currentWriteCol > lastColWritten) lastColWritten = currentWriteCol;
    }

    /**
     * Sets the mark at the currentWriteCol.
     */
    public void setMark() {
        mark = currentWriteCol;
    }

    /**
     * Moves the currentWriteCol to the position of the mark.
     */
    public void gotoMark() {
        if (this.mark != -1) {
            currentWriteCol = mark;
            if (currentWriteCol > lastColWritten) lastColWritten = currentWriteCol;
        }
    }

    /**
     * Clears the mark.
     */
    public void clearMark() {
        mark = -1;
    }

    /**
     * Clears the score and resets the currentWriteCol.
     */
    public void resetPattern() {
        this.controller.clearScore();
        this.currentWriteCol = 0;
        lastColWritten = currentWriteCol;
    }

    /**
     * getter.
     *
     * @return [CA] columna on s'escriurà el pròxim element / [EN] column where the next element will be written
     */
    public int getCurrentWriteCol() {
        return currentWriteCol;
    }

    public void setCurrentWriteCol(int currentWriteCol) {
        this.currentWriteCol = currentWriteCol;
        if (currentWriteCol > lastColWritten) lastColWritten = currentWriteCol;
    }

    public int getLastColWritten() {
        return lastColWritten;
    }

    public void setLastColWritten(int lastColWritten) {
        this.lastColWritten = lastColWritten;
    }

    public int getStopCol() {
        return stopCol;
    }

    public void setStopCol(int c) {
        stopCol = c;
        stopMarkerValid = true;
    }

    /**
     * [CA] La primera columna amb música i la que ve després de l'última: notes (no les de
     * l'acompanyament), acords i lletra.
     * [EN] First column with music and the one after the last: notes, chords and lyrics.
     */
    public int[] contentRange() {
        int ini = Integer.MAX_VALUE, fi = computeNoteEndCol();
        int chordTrackId = controller.getMixer().getChordTrackId();
        for (int col = 0; col < fi && ini == Integer.MAX_VALUE; col++) {
            for (int row = 0; row < nKeys; row++) {
                MyGridSquare sq = getGridSquare(row, col);
                if (sq == null) continue;
                for (MyGridSquare.SubSquare note : sq.getPoliNotes()) {
                    if (note.getTrack() != chordTrackId) ini = Math.min(ini, col);
                }
            }
        }
        for (Integer k : chordSymbolLine.keySet()) {
            ini = Math.min(ini, k);
            fi = Math.max(fi, k + 1);
        }
        if (controller.getMyLyrics() != null) {
            for (List<MyLyrics.LyricSegment> l : controller.getMyLyrics().getLyricsByTrack().values()) {
                for (MyLyrics.LyricSegment x : l) {
                    ini = Math.min(ini, x.col);
                    fi = Math.max(fi, x.col + 1);
                }
            }
        }
        return new int[]{ini == Integer.MAX_VALUE ? 0 : ini, fi};
    }

    /**
     * [CA] Retorna la columna just després del NOTE_OFF de l'última nota en
     * qualsevol track que no sigui el track d'acords.
     * <p>
     * [EN] Returns the column just after the NOTE_OFF of the last note in
     * any track that is not the chord track.
     *
     * @return [CA] columna de final de l'última nota / [EN] column after last note end
     */
    public int computeNoteEndCol() {
        int chordTrackId = controller.getMixer().getChordTrackId();
        int upper = Math.min(getLastColWritten(), getNumCols() - 1);
        for (int col = upper; col >= 0; col--) {
            for (int row = 0; row < nKeys; row++) {
                MyGridSquare sq = getGridSquare(row, col);
                if (sq != null) {
                    for (MyGridSquare.SubSquare note : sq.getPoliNotes()) {
                        if (note.getTrack() != chordTrackId) return col + 1;
                    }
                }
            }
        }
        return 0;
    }

    /**
     * [CA] Estén {@code stopCol} per cobrir el compàs que conté
     * {@code noteCol}. Operació O(1) que només creix, mai retrocedeix.
     * <p>
     * <b>Actualment no la crida ningú.</b> Servia per anar movent la doble barra
     * a mesura que s'escrivien notes; ara {@code stopCol} es recalcula només en
     * reproduir i en desar (vegeu {@link #updateStopMarker()}), i durant l'edició
     * la barra ha de quedar quieta. Es manté per si es vol recuperar aquell
     * comportament; si es fa servir, cal saber que actualitza {@code stopCol}
     * però no la durada de l'últim acord ni {@code stopMarkerValid}.
     * <p>
     * [EN] Extends {@code stopCol} to cover the measure containing
     * {@code noteCol}. O(1) operation that only grows, never shrinks.
     * <p>
     * <b>Currently unused.</b> It used to move the double bar along as notes
     * were written; {@code stopCol} is now recomputed only on playback and on
     * save (see {@link #updateStopMarker()}), and while editing the bar must
     * stay put. Kept in case that behaviour is wanted back; if used, note that
     * it updates {@code stopCol} but neither the last chord's duration nor
     * {@code stopMarkerValid}.
     *
     * @param noteCol [CA] columna de la nota afegida / [EN] column of the added note
     */
    public void expandStopIfNeeded(int noteCol) {
        int colsPerMeasure = Settings.getnColsBeat() * getNumBeatsMeasure();
        if (colsPerMeasure <= 0) colsPerMeasure = 1;
        int needed = ((noteCol + colsPerMeasure) / colsPerMeasure) * colsPerMeasure;
        needed = Math.min(needed, getNumCols());
        if (needed > stopCol) stopCol = needed;
    }

    /**
     * [CA] Recalcula {@code endOfScore} (final de l'última nota o posició de
     * l'últim acord), estableix {@code stopCol} al final del compàs que conté
     * {@code endOfScore} i actualitza la durada de l'últim acord del
     * {@code chordSymbolLine}. S'ha de cridar tant en afegir com en esborrar
     * notes.
     * <p>
     * [CA] <b>L'últim acord és un cas a part.</b> Els altres acaben on comença
     * el següent ({@code calcNcols}); l'últim no en té cap, i arribava només
     * fins a {@code playCol + 1} —una sola columna— sempre que no hi hagués
     * notes més enllà. Ara arriba fins al <b>final del seu compàs</b>, o fins a
     * la doble barra si aquesta cau abans, i mai no s'escurça per sota d'on
     * arriben les notes. Per això el seu càlcul va després del de
     * {@code stopCol}, que n'és el sostre.
     * <p>
     * [EN] Recomputes {@code endOfScore} (end of the last note or last chord
     * position), sets {@code stopCol} to the end of the measure containing
     * {@code endOfScore}, and updates the duration of the last chord in
     * {@code chordSymbolLine}. Must be called both when adding and when
     * deleting notes.
     * <p>
     * [EN] <b>The last chord is a special case.</b> Every other chord ends
     * where the next one starts ({@code calcNcols}); the last one has no next,
     * and only reached {@code playCol + 1} —a single column— whenever no note
     * went further. It now reaches the <b>end of its measure</b>, or the double
     * bar if that falls earlier, and is never shortened below where the notes
     * reach. Hence it is computed after {@code stopCol}, which is its ceiling.
     * <p>
     * [CA] {@code stopCol} cau just després de l'últim compàs amb contingut,
     * sense arrodonir a pàgines senceres. Si la partitura no en té
     * ({@code endOfScore <= 0}), es queda amb el mínim d'una pàgina però
     * {@code stopMarkerValid} val <b>fals</b>: sense notes ni acords no hi ha
     * cap final que dibuixar, i aquell valor només serveix als qui llegeixen
     * {@code stopCol} com a límit (el buffer del metrònom, la reproducció).
     * <p>
     * [EN] {@code stopCol} falls right after the last measure with content, with
     * no rounding up to whole pages. If the score has none
     * ({@code endOfScore <= 0}), it keeps the one-page minimum but
     * {@code stopMarkerValid} is <b>false</b>: with no notes and no chords there
     * is no end to draw, and that value only serves those who read
     * {@code stopCol} as a limit (the metronome buffer, playback).
     */
    public void updateStopMarker() {
        int noteEnd = computeNoteEndCol();
        setLastColWritten(noteEnd > 0 ? noteEnd - 1 : 0);

        // Find last valid chord
        Integer lastBeatCol = null;
        for (Integer k : chordSymbolLine.keySet()) {
            Chord c = chordSymbolLine.get(k);
            if (c != null && c.isValidChord() && c.getRoot() != Settings.USE_INFO_AS_SIMBOL) {
                if (lastBeatCol == null || k > lastBeatCol) lastBeatCol = k;
            }
        }

        int playCol = -1;
        int endOfScore;
        if (lastBeatCol != null) {
            Chord lastChord = chordSymbolLine.get(lastBeatCol);
            playCol = lastBeatCol + lastChord.getBeatColOffset();
            endOfScore = Math.max(noteEnd, playCol + 1);
        } else {
            endOfScore = noteEnd;
        }
        // Una repetició o un final marcat més enllà de l'última nota també és contingut.
        if (endOfScore > 0) {
            for (Map.Entry<Integer, ScoreChange> e : getChangeMap().entrySet()) {
                if (!e.getValue().repeats.isEmpty()) endOfScore = Math.max(endOfScore, e.getKey());
            }
        }

        int colsPerMeasure = Settings.getnColsBeat() * getNumBeatsMeasure();
        if (colsPerMeasure <= 0) colsPerMeasure = 1;
        int minStopCol = Settings.getnColsCam(); // sempre almenys una pàgina
        if (endOfScore <= 0) {
            // Sense contingut no hi ha final. stopCol es queda amb el mínim
            // d'una pàgina perquè qui el llegeix tingui un valor sensat (el
            // buffer del metrònom, els límits de la graella), però el marcador
            // NO es valida: una partitura buida no ha de dibuixar doble barra.
            //
            // Aquest mínim, a més, es calcula amb l'amplada de pàgina vigent
            // ARA (Settings.getnColsCam()), i en canviar el compàs base
            // refreshAfterChangeMapEdit crida aquest mètode ABANS que
            // applyChangesAt actualitzi Settings: validar-lo aquí deixava la
            // barra plantada al mig de la pàgina nova.
            stopCol = minStopCol;
            stopMarkerValid = false;
            return;
        }
        // La doble barra va just després de l'últim compàs amb contingut. NO
        // s'arrodoneix a una pàgina sencera: amb minStopCol la barra d'una
        // partitura curta saltava al final de la pàgina, que no és cap final de
        // res. El mínim d'una pàgina només val per al cas buit de sota, on
        // stopCol no és un final sinó un límit per a qui el llegeix.
        stopCol = ((endOfScore + colsPerMeasure - 1) / colsPerMeasure) * colsPerMeasure;
        stopCol = Math.min(stopCol, getNumCols());
        stopMarkerValid = true;

        // L'últim acord s'estén fins al final del seu compàs —o fins a la doble
        // barra, si aquesta cau abans—, i mai no s'escurça per sota d'on arriben
        // les notes. Ha d'anar DESPRÉS del càlcul de stopCol, que és el seu
        // sostre. Abans l'últim acord acabava a playCol + 1, o sigui que durava
        // una sola columna sempre que no hi hagués notes més enllà.
        int chordEnd = 0;
        if (lastBeatCol != null) {
            Chord lastChord = chordSymbolLine.get(lastBeatCol);
            int measureEnd = (playCol / colsPerMeasure + 1) * colsPerMeasure;
            chordEnd = Math.min(Math.max(noteEnd, measureEnd), stopCol);
            int newNcols = Math.max(1, chordEnd - playCol);
            if (newNcols != lastChord.getNCols()) {
                removeChordMidiNotes(lastBeatCol);
                lastChord.setNCols(newNcols);
                MyTrack track = controller.getMixer().getChordTrack();
                if (track != null) {
                    int channel = controller.getMixer().getCurrentChannelOfTrack(track.getId());
                    int velocity = track.getVelocity();
                    int savedCol = currentWriteCol;
                    for (int midiNote : lastChord.getMidiNotes()) {
                        currentWriteCol = playCol;
                        placeNote(midiNote, newNcols, false, false, channel, track.getId(), velocity);
                    }
                    currentWriteCol = savedCol;
                }
            }
        }

        // lastColWritten ha de cobrir TOT el que hi ha escrit a la graella, i les
        // notes de la pista d'acords també hi són. computeNoteEndCol no les compta
        // —i no les ha de comptar, o l'últim acord s'allargaria a si mateix—, o
        // sigui que en una partitura NOMÉS d'acords noteEnd valia 0 i això deixava
        // lastColWritten a 0: el bucle de desat talla a `col == lastColWritten` i
        // el fitxer sortia sense cap nota, diguessis el que diguessis a la
        // pregunta de desar-les.
        int contentEnd = Math.max(noteEnd, chordEnd);
        setLastColWritten(contentEnd > 0 ? contentEnd - 1 : 0);
    }

    /**
     * [CA] Recompta les notes de cada pista a partir de la graella i hi posa el
     * comptador {@code nNotes}. És el comptador que decideix quines pistes són
     * fantasma ({@code MyMixer.removeEmptyTracks}), què ensenya el mesclador i
     * què es desa al fitxer.
     * <p>
     * [CA] Es manté per increments ({@code oneNoteMore}/{@code oneNoteLess}) des
     * d'una vintena de llocs, i la pista d'acords el desbocava: cada
     * {@code placeChordMidiNotes} incrementa, i les treu
     * {@code removeNoteFromSquare}, que no decrementa. Col·locar i moure acords
     * el feia créixer sense fre —s'han vist fitxers amb {@code nNotes=155713} en
     * una partitura de tres acords. Recomptar és O(graella) i es fa un sol cop,
     * en desar i en acabar de carregar.
     * <p>
     * [EN] Recounts each track's notes from the grid and sets its {@code nNotes}
     * counter, the one that decides which tracks are ghosts
     * ({@code MyMixer.removeEmptyTracks}), what the mixer shows and what is
     * written to the file. It is kept by increments
     * ({@code oneNoteMore}/{@code oneNoteLess}) from a score of places, and the
     * chord track ran away with it: every {@code placeChordMidiNotes}
     * increments, while {@code removeNoteFromSquare} does not decrement.
     * Recounting is O(grid) and happens once, on save and at the end of a load.
     */
    public void refreshTrackNoteCounts() {
        java.util.Map<Integer, Long> counts = new java.util.HashMap<>();
        int upper = Math.min(getLastColWritten(), getNumCols() - 1);
        for (int row = 0; row < nKeys; row++) {
            for (int col = 0; col <= upper; col++) {
                MyGridSquare sq = getGridSquare(row, col);
                if (sq == null) continue;
                for (MyGridSquare.SubSquare note : sq.getPoliNotes()) {
                    // Només els caps: una nota llarga és un sol apunt del comptador.
                    if (note.isLinked()) continue;
                    counts.merge(note.getTrack(), 1L, Long::sum);
                }
            }
        }
        MyMixer mixer = controller.getMixer();
        for (int i = 0; i < mixer.getnTracks(); i++) applyNoteCount(mixer.getTrackFromId(i), counts);
        applyNoteCount(mixer.getChordTrack(), counts);
        applyNoteCount(mixer.getDrumsTrack(), counts);
    }

    /** Posa a {@code track} el recompte que li toca de {@code counts}. */
    private void applyNoteCount(MyTrack track, java.util.Map<Integer, Long> counts) {
        if (track == null) return;
        long n = counts.getOrDefault(track.getId(), 0L);
        track.setnNotes(n);
        if (n > 0) track.setIsNew(false);
    }

    /**
     * Places an ascending scale, starting on midiKey (each note is nCols in
     * length). The currentWriteCol is updated.
     *
     * @param midiKey [CA] nota MIDI de la tònica / [EN] MIDI note of the tonic
     * @param ncols [CA] durada en columnes / [EN] duration in columns
     * @param mutted [CA] cert si la nota va silenciada / [EN] true if the note is muted
     */
    public void placeScaleUp(int midiKey, int ncols, boolean mutted) {
        int[] relativeScale = new int[]{0, 2, 4, 5, 7, 9, 11, 12};
        for (int i = 0; i < 8; i++) {
            this.placeNote(relativeScale[i] + midiKey, ncols, mutted);
        }
    }

    /**
     * Places a descending scale, starting at midiKey (nCols is the note
     * duration). The currentWriteCol is updated.
     *
     * @param midiKey [CA] nota MIDI de la tònica / [EN] MIDI note of the tonic
     * @param ncols [CA] durada en columnes / [EN] duration in columns
     * @param mutted [CA] cert si la nota va silenciada / [EN] true if the note is muted
     */
    public void placeScaleDown(int midiKey, int ncols, boolean mutted) {
        int[] relativeScale = new int[]{12, 11, 9, 7, 5, 4, 2, 0};
        for (int i = 0; i < 8; i++) {
            this.placeNote(relativeScale[i] + midiKey, ncols, mutted);
        }
    }

    /**
     * Places a sustained note from the beginning to the end of the grid,
     * without touching the currentWriteCol.
     *
     * @param midi [CA] nota MIDI absoluta / [EN] absolute MIDI note
     * @param mutted [CA] cert si la nota va silenciada / [EN] true if the note is muted
     */
    public void placeSustained(int midi, boolean mutted) {
        int row = ToneRange.midiToKeyId(midi);
        for (int i = 0; i < lastColWritten; i++) {
            MyTrack tr = this.controller.getMixer().getCurrentTrack();
            tr.oneNoteMore();
            this.addNoteToSquare(row,i,1,Settings.getnRowsSquare(),(MyComponent) this,this.controller,this,this.controller.getCam(),
                    this.controller.getMixer().getCurrentChannelOfCurrentTrack(), this.controller.getMixer().getCurrentTrackId(),
                    this.controller.getMixer().getCurrentTrack().getVelocity(), true, mutted, true, false);
//            grid[row][i].setOn();
        }
    }

    /**
     * Checks whether the grid is over (to prevent further placements). A
     * security margin is defined in Settings.END_COL_MARGIN.
     *
     * @return [CA] cert si s'ha arribat prop del final del buffer / [EN] true if the end of the buffer is near
     */
    public boolean isOver() {
        int margin = Settings.END_COL_MARGIN;
        boolean over = (this.currentWriteCol >= (this.nCols - margin));
        //System.out.println("MyPatternScore::isOver() currWriteCol, over " + this.currentWriteCol + ", " + over);
        return over;
    }

    /**
     * Appends a new message to the current message at the currentWriteCol+delay
     * of the score::messages Map, without updating the currentWriteCol.
     *
     * @param message [CA] text del missatge / [EN] message text
     * @param delay [CA] columnes de retard abans de mostrar-lo / [EN] delay in columns before showing it
     */
    public void placeAppendMessage(String message, int delay) {
        String mess = this.messages.get(currentWriteCol + delay);
        if (mess != null) {
            mess = mess + "; " + message;
        } else {
            mess = message;
        }
        int col = currentWriteCol + delay;
        this.messages.put(col, mess);
        if (col+1>lastColWritten) lastColWritten = col+1;
    }

    /**
     * Appends a new midi message to the current message at the currentWriteCol
     * of the score::midiMessages Map, without updating the currentWriteCol.
     *
     * @param message [CA] missatge MIDI a encuar / [EN] MIDI message to queue
     */
    public void placeAppendMidiMessage(MidiMessage message) {
        ArrayList<MidiMessage> mess = this.midiMessages.get(currentWriteCol);
        if (mess==null){
            mess = new ArrayList<>();
        }
        mess.add(message);
        this.midiMessages.put(currentWriteCol, mess);
        if (getCurrentWriteCol()+1>getLastColWritten()) setLastColWritten(getCurrentWriteCol()+1);
    }

    /**
     * Places the notes of a chord (each note ncols wide). The currentWriteCol
     * is updated.
     *
     * @param chord [CA] acord a dibuixar / [EN] chord to draw
     * @param ncols [CA] durada en columnes / [EN] duration in columns
     * @param mutted [CA] cert si la nota va silenciada / [EN] true if the note is muted
     */
    public void placeChord(Chord chord, int ncols, boolean mutted) {
        int[] midiChord = chord.getMidiNotes();
        int oldCol = currentWriteCol;
        for (int j = 0; j < midiChord.length; j++) {
            this.currentWriteCol = oldCol;
            this.placeNote(midiChord[j], ncols, false);
        }
        currentWriteCol = oldCol + ncols;
        if (currentWriteCol > lastColWritten) lastColWritten = currentWriteCol;
    }

    /**
     * Places a chord at the currentWriteCol in the background chord Map,
     * without updating the currentWriteCol.
     *
     * @param chord [CA] acord a dibuixar / [EN] chord to draw
     */
    public void placeBackgroundChord(Chord chord) {
        this.backgroundChordLine.put(currentWriteCol, chord);
        if (getCurrentWriteCol()+1>getLastColWritten()) setLastColWritten(getCurrentWriteCol()+1);
    }

    public void removeChordSymbol(int col) {
        removeChordMidiNotes(col);
        Integer prevCol = prevChordCol(col);
        if (prevCol != null) removeChordMidiNotes(prevCol);
        this.chordSymbolLine.remove(col);
        if (prevCol != null) {
            Chord prevChord = chordSymbolLine.get(prevCol);
            if (prevChord != null) {
                MyTrack track = this.controller.getMixer().getChordTrack();
                if (track != null) placeChordMidiNotes(prevCol, prevChord, track);
            }
        }
        updateStopMarker();
    }

    private void removeChordMidiNotes(int col) {
        Chord old = this.chordSymbolLine.get(col);
        if (old == null || !old.isValidChord()
                || old.getRoot() == Settings.USE_INFO_AS_SIMBOL) return;
        MyTrack track = this.controller.getMixer().getChordTrack();
        if (track == null) return;
        int channel = this.controller.getMixer().getCurrentChannelOfTrack(track.getId());
        int playCol = col + old.getBeatColOffset();
        // L'extensió que cal netejar és la més llarga de les dues: la que el
        // Chord recorda (pot estar desfasada, sobretot si dues columnes
        // comparteixen el mateix objecte) i la que va fins al següent acord.
        // Si en quedava una cua d'enllaços, un acord igual col·locat al mig
        // trobava el seu primer quadre ja ocupat per una continuació
        // (addNote conserva el que hi ha) i no tornava a atacar.
        int ncols = Math.max(1, Math.max(old.getNCols(), calcNcols(col, old)));
        for (int midiNote : old.getMidiNotes()) {
            int row = ToneRange.midiToKeyId(midiNote);
            for (int c = playCol; c < playCol + ncols; c++) {
                removeNoteFromSquare(row, c, channel, track.getId());
            }
        }
    }

    private int calcNcols(int col, Chord chord) {
        Integer nextCol = nextChordCol(col);
        int nextPlayCol = (nextCol != null)
                ? nextCol + chordSymbolLine.get(nextCol).getBeatColOffset()
                : getNumCols();
        return Math.max(1, nextPlayCol - (col + chord.getBeatColOffset()));
    }

    private void placeChordMidiNotes(int col, Chord chord, MyTrack track) {
        if (!chord.isValidChord() || chord.getRoot() == Settings.USE_INFO_AS_SIMBOL) return;
        int ncols = calcNcols(col, chord);
        chord.setNCols(ncols);
        int channel = this.controller.getMixer().getCurrentChannelOfTrack(track.getId());
        int velocity = track.getVelocity();
        int playCol = col + chord.getBeatColOffset();
        int savedCol = currentWriteCol;
        for (int midiNote : chord.getMidiNotes()) {
            // Netegem abans el tram: una nota de l'acord que ja hi sigui (cap o
            // continuació) faria que addNote descartés la nova i no ataqués.
            int row = ToneRange.midiToKeyId(midiNote);
            for (int c = playCol; c < playCol + ncols; c++) {
                removeNoteFromSquare(row, c, channel, track.getId());
            }
            this.currentWriteCol = playCol;
            this.placeNote(midiNote, ncols, false, false, channel, track.getId(), velocity);
        }
        currentWriteCol = savedCol;
    }

    private Integer prevChordCol(int col) {
        Integer prev = null;
        for (Integer k : chordSymbolLine.keySet()) {
            if (k < col && (prev == null || k > prev)) prev = k;
        }
        return prev;
    }

    private Integer nextChordCol(int col) {
        Integer next = null;
        for (Integer k : chordSymbolLine.keySet()) {
            if (k > col && (next == null || k < next)) next = k;
        }
        return next;
    }

    /**
     * Places a chord at the given beat-start column, updating MIDI notes so
     * each chord lasts until the next chord (or end of score).
     */
    public void placeChordSymbol(Chord chord, int col) {
        MyMixer mixer = this.controller.getMixer();
        int oldCurrentTrack = mixer.getCurrentTrackId();
        // Remove old notes at this col and at the previous chord (its duration changes)
        removeChordMidiNotes(col);
        Integer prevCol = prevChordCol(col);
        if (prevCol != null) removeChordMidiNotes(prevCol);
        // Update map
        this.chordSymbolLine.put(col, chord);
        // Ensure chord track exists
        MyTrack track = mixer.getChordTrack();
        if (track == null) {
            track = new MyTrack(mixer.getChordTrackId(), mixer.getChordTrackName());
            this.controller.addChordTrackAndInstrumentToMixer(track);
            track = mixer.getChordTrack();
        }
        // Re-place previous chord with its new (shorter) duration
        if (prevCol != null) {
            Chord prevChord = chordSymbolLine.get(prevCol);
            if (prevChord != null) placeChordMidiNotes(prevCol, prevChord, track);
        }
        // Place new chord
        placeChordMidiNotes(col, chord, track);
        mixer.setCurrentTrack(oldCurrentTrack);
        updateStopMarker();
    }

    public Chord getChordSymbol(int col) {
        Chord chord = this.chordSymbolLine.get(col);
        return chord;
    }

    public boolean hasAnyChords() {
        return chordSymbolLine.values().stream().anyMatch(c -> c != null && c.isValidChord());
    }

    /**
     * [CA] Cert quan la partitura no té ni notes ni acords. És la condició que
     * fa que el botó PDF ofereixi un dodecagrama en blanc en comptes d'imprimir
     * la partitura.
     * <p>
     * Amb acords i sense notes la partitura NO és buida: hi ha contingut a
     * imprimir.
     * <p>
     * [EN] True when the score has neither notes nor chords. It is the condition
     * that makes the PDF button offer a blank dodecagram instead of printing the
     * score.
     * <p>
     * A score with chords and no notes is NOT empty: there is content to print.
     *
     * @return [CA] cert si la partitura és buida / [EN] true if the score is empty
     */
    public boolean isBlankScore() {
        return computeNoteEndCol() == 0 && !hasAnyChords();
    }

    public void placeChordSymbol(Chord chord) {
        placeChordSymbol(chord,currentWriteCol);
    }

    /**
     * Places a text sympbol at the currentWriteCol of the chordSympbol line
     * Map, without updating the currentWriteCo. To place a symbol a dummy chord
     * is created with midiRoot set to -1 and the symbol text copied on the info
     * field of the chord.
     *
     * @param simbol [CA] símbol d'acord a col·locar / [EN] chord symbol to place
     */
    public void placeSimbolInChordLine(String simbol) {
        Chord ch = new Chord(Settings.USE_INFO_AS_SIMBOL, null, -1, simbol); // if root = -13, use info as simbol
        this.chordSymbolLine.put(currentWriteCol, ch);
        if (getCurrentWriteCol()+1>getLastColWritten()) setLastColWritten(getCurrentWriteCol()+1);
    }

    /**
     * Places a stop for the background chord at the currentWriteCol of the
     * backgroundChordLine Map, without updating the currentWriteCo. To place a
     * stop, a dummy chord is created with midiRoot = Settings.IS_STOP_CHORD.
     */
    public void placeStopBackgroundChord() {
        Chord stopChord = new Chord(Settings.IS_STOP_CHORD, null, -1, "Stop current background chord");
        this.backgroundChordLine.put(currentWriteCol, stopChord);
        if (getCurrentWriteCol()+1>getLastColWritten()) setLastColWritten(getCurrentWriteCol()+1);
    }
    
    /**
     * Places and end to the score.
     */
    public void placeEndScore(){
//        Chord endChord = new Chord(Settings.END,null,-1,"End score");
//        this.backgroundChordLine.put(currentWriteCol, endChord);
        if (getCurrentWriteCol()+1>getLastColWritten()) setLastColWritten(getCurrentWriteCol()+1);
    }

    /**
     * Given a chord and an arpeggio structure, it places the arpeggio at the
     * currentWriteCol (each note is ncols wide). The currentWriteCol is
     * updated.
     *
     * @param chord [CA] acord a dibuixar / [EN] chord to draw
     * @param arpeggiatura, an array of chord positions, stating the order in
     * which each chord note must be placed (first chord note = 1)
     * @param ncols [CA] durada en columnes / [EN] duration in columns
     * @param mutted [CA] cert si la nota va silenciada / [EN] true if the note is muted
     */
    public void placeArpeggio(Chord chord, int[] arpeggiatura, int ncols, boolean mutted) {
        int[] midiChord = chord.getMidiNotes();
        int[] arpeggioStructure = new int[arpeggiatura.length];
        for (int i = 0; i < arpeggioStructure.length; i++) {
            arpeggioStructure[i] = midiChord[arpeggiatura[i] - 1];
        }
        for (int j = 0; j < arpeggioStructure.length; j++) {
            int midi = arpeggioStructure[j];
            this.placeNote(midi, ncols, mutted);
        }
    }

    public void placePhrase(int midiBass, String[] notes, boolean mutted) {
        int totalCols = 0;
        for (String note : notes) {
            MyNote n = new MyNote(note,this);
            int ncols = n.getNcols();
            totalCols+=ncols;
            int pitch = n.getPitch();
            boolean linked = n.isLinked();
            if (pitch == Settings.REST) {
                this.skipCols(ncols);
            } else {
//                System.out.println("MyPatternScore.placePhrase: "+(pitch+root+midiKey));
                placeNote(pitch + midiBass, ncols, mutted, linked);
            }
        }
//        return totalCols;
    }

    public int phraseLength(String[] notes) {
        int totalCols = 0;
        for (String note : notes) {
            MyNote n = new MyNote(note,this);
            int ncols = n.getNcols();
            totalCols+=ncols;
        }
        return totalCols;
    }

    /**
     * Places a chord progression (each note is ncols wide). The currentWriteCol
     * is updated.
     *
     * @param progression [CA] progressió d'acords a col·locar / [EN] chord progression to place
     * @param ncols [CA] durada en columnes / [EN] duration in columns
     * @param mutted [CA] cert si la nota va silenciada / [EN] true if the note is muted
     */
    public void placeProgression(ChordProgression progression, int ncols, boolean mutted) {
        progression.setIterator();
        while (progression.hasNextChord()) {
            placeChord(progression.nextChord(), ncols, mutted);
        }
    }

    /**
     * Deletes the previous column of the grid without moving the
     * currentWriteCol. It is used to separate two elements that, otherwise,
     * would overlap.
     *
     */
    public void deletePreviousCol() {
        int col = currentWriteCol - 1;
        if (col < 0) return;
        for (int row = 0; row < nKeys; row++) {
            this.grid[row + BUFFER][col] = null;
        }
    }

    /**
     * Places a midi note ncols wide at the currentWriteCol, and updates the
     * currentWriteCol.For drawing purposess if the argument "mutted" is true
     * the corresponding grid square is mutted.
     *
     * @param midi [CA] nota MIDI absoluta / [EN] absolute MIDI note
     * @param ncols [CA] durada en columnes / [EN] duration in columns
     * @param mutted [CA] cert si la nota va silenciada / [EN] true if the note is muted
     * @param linked [CA] cert si continua la nota anterior / [EN] true if it continues the previous note
     */
    public void placeNote(int midi, int ncols, boolean mutted, boolean linked) {
        int channel = this.controller.getMixer().getCurrentChannelOfCurrentTrack();
        int track = this.controller.getMixer().getCurrentTrackId();
        int velocity = this.controller.getMixer().getCurrentTrack().getVelocity();
        placeNote(midi, ncols, mutted, linked, channel, track, velocity);
    }

    public void placeNote(int midi, int ncols, boolean mutted) {
        boolean linked = false;
        placeNote(midi,ncols,mutted,linked);
    }
    
    /**
     * [CA] Col·loca una nota a una fila concreta de la graella, sense passar per
     * {@link ToneRange#midiToKeyId(int)}. És el camí de la percussió, on la fila
     * ja ve calculada i no s'hi val a transposar per octaves.
     * <p>
     * [EN] Places a note at a specific grid row, bypassing
     * {@link ToneRange#midiToKeyId(int)}. This is the drum path, where the row
     * is already computed and octave-shifting would be wrong.
     *
     * @param row      [CA] fila de la graella / [EN] grid row
     * @param ncols    [CA] durada en columnes / [EN] duration in columns
     * @param linked   [CA] cert si continua la nota anterior / [EN] true if it continues the previous note
     * @param channel  [CA] canal MIDI / [EN] MIDI channel
     * @param trackId  [CA] identificador de pista / [EN] track identifier
     * @param velocity [CA] velocitat MIDI / [EN] MIDI velocity
     */
    public void placeNoteAtRow(int row, int ncols, boolean linked, int channel, int trackId, int velocity) {
        int col = currentWriteCol;
        if (row < 0 || row >= nKeys) return;
        for (int i = 0; i < ncols; i++) {
            boolean lnkd = (i > 0) || linked;
            MyTrack tr = this.controller.getMixer().getTrackFromId(trackId);
            tr.oneNoteMore();
            this.addNoteToSquare(row, col, 1, Settings.getnRowsSquare(), (MyComponent) this, this.controller, this, this.controller.getCam(),
                    channel, trackId, velocity, true, false, lnkd, tr.isDotted());
            col++;
        }
        this.currentWriteCol = col;
        if (currentWriteCol > lastColWritten) lastColWritten = currentWriteCol;
    }

    /**
     * [CA] Col·loca una nota a la graella a partir de la seva altura MIDI de
     * <b>dibuix</b> (no la que sona: qui passa d'una a l'altra és el
     * {@code displayOffset} de la pista).
     * <p>
     * Si l'altura cau fora de [{@code lowestMidi}, {@code highestMidi}],
     * {@link ToneRange#midiToKeyId(int)} la desplaça per octaves fins encabir-la:
     * es conserva el nom de la nota i es perd el registre. Qui carrega un MIDI
     * compta aquests casos i n'avisa l'usuari. <b>És irreversible en desar</b>:
     * la graella només guarda la fila ja desplaçada.
     * <p>
     * [EN] Places a note on the grid from its <b>drawn</b> MIDI pitch (not the
     * sounding one: the track's {@code displayOffset} converts between them).
     * <p>
     * If the pitch falls outside [{@code lowestMidi}, {@code highestMidi}],
     * {@link ToneRange#midiToKeyId(int)} shifts it by octaves until it fits:
     * the note name is kept and the register is lost. MIDI loading counts these
     * and warns the user. <b>This is irreversible once saved</b>: the grid only
     * holds the already-shifted row.
     *
     * @param midi     [CA] altura MIDI de dibuix / [EN] drawn MIDI pitch
     * @param ncols    [CA] durada en columnes / [EN] duration in columns
     * @param mutted   [CA] cert si la nota va silenciada / [EN] true if the note is muted
     * @param linked   [CA] cert si continua la nota anterior / [EN] true if it continues the previous note
     * @param channel  [CA] canal MIDI / [EN] MIDI channel
     * @param trackId  [CA] identificador de pista / [EN] track identifier
     * @param velocity [CA] velocitat MIDI / [EN] MIDI velocity
     */
    public void placeNote(int midi, int ncols, boolean mutted, boolean linked, int channel, int trackId, int velocity) {
        int col = currentWriteCol;
        int keyId = ToneRange.midiToKeyId(midi);
        // midiToKeyId desplaça per octaves fins encabir la nota, però els seus dos
        // while no tenen topall: si el rang del teclat fos més estret que una octava
        // (lowestMidi/highestMidi es poden posar a mà a config.properties), en tornaria
        // un de fora de 0..nKeys-1. Igual que placeNoteAtRow, descartem la nota en
        // comptes d'indexar fora del grid.
        if (keyId < 0 || keyId >= nKeys) return;
        for (int i = 0; i < ncols; i++) {
            boolean lnkd = true;
            if (i==0) lnkd = linked;
            //MyGridSquare sq = grid[keyId][col];
            MyMixer mixer = this.controller.getMixer();
            MyTrack tr = mixer.getTrackFromId(trackId); 
            tr.oneNoteMore();
            this.addNoteToSquare(keyId,col,1,Settings.getnRowsSquare(),(MyComponent) this,this.controller,this,this.controller.getCam(),
                channel, trackId, velocity, true, mutted, lnkd, tr.isDotted());
            col++;
//            grid[row][col].setLinked(true);
        }
        this.currentWriteCol = col;
        if (currentWriteCol > lastColWritten) 
            lastColWritten = currentWriteCol;
//        grid[row][col].setLinked(linked);
    }

    /**
     *
     */
    /**
     * Sets the notes for a chromatic descent.
     * 
     */
    public void placeChromaticDescendingScore() {
        this.setCurrentWriteCol(0);
        do {
            for (int iDkey = 0; iDkey < nKeys; iDkey++) {
                int midi = ToneRange.keyIdToMidi(iDkey);
                this.placeNote(midi, 2, false);
//                    MyTrack tr = this.controller.getMixer().getCurrentTrack();
////                    tr.oneNoteMore();
////                    grid[row][col+1].addNote(this.controller.getMixer().getCurrentChannelOfCurrentTrack(),this.controller.getMixer().getCurrentTrackId(),
////                            this.controller.getMixer().getCurrentTrack().getVelocity(),true,false,true,false);
//                    tr.oneNoteMore();
//                    grid[row][col].addNote(this.controller.getMixer().getCurrentChannelOfCurrentTrack(),this.controller.getMixer().getCurrentTrackId(),
//                            this.controller.getMixer().getCurrentTrack().getVelocity(),true,false,false,false);
//                    // grid[row][col].setOn();
//
//                else {
//                    MyTrack tr = this.controller.getMixer().getCurrentTrack();
//                    tr.oneNoteLess();
//                    grid[row][col].removeNote(this.controller.getMixer().getCurrentChannelOfCurrentTrack(), this.controller.getMixer().getCurrentTrackId());
//                }
            }
        } while (this.currentWriteCol < nCols - nKeys * 2);
//        int col = this.currentWriteCol - 2;
//        for (int row = 0; row < nKeys; row++) {
//            this.placeNote(ToneRange.keyIdToMidi(row),2,false);
////            MyTrack tr = this.controller.getMixer().getCurrentTrack();
////            tr.oneNoteMore();
////            grid[row][col].addNote(this.controller.getMixer().getCurrentChannelOfCurrentTrack(), this.controller.getMixer().getCurrentTrackId(),
////                    this.controller.getMixer().getCurrentTrack().getVelocity(),true,false,false,false);
////            // grid[row][col].setOn();
//        }        
        this.controller.getAllPurposeScore().setLastColWritten(this.currentWriteCol + 1);
    }

    /**
     * [CA] Retorna el rang MIDI visual [lo, hi] de l'instrument lead actual.
     * En mode metallòfon: rang brut del grid. Altrament: rang de l'instrument
     * ajustat pel displayOffset, lo clamped al grid, hi sense clamp (per
     * permetre el check +12 sense desplaçar innecessàriament midiKey).
     * <p>
     * [EN] Returns the visual MIDI range [lo, hi] of the current lead instrument.
     * In metallophone mode: raw grid range. Otherwise: instrument range adjusted
     * by displayOffset, lo clamped to grid, hi unclamped.
     */
    public int[] getLeadInstrumentVisualRange() {
        if (ToneRange.isMetallophone()) {
            return new int[]{ToneRange.getLowestMidi(), ToneRange.getHighestMidi()};
        }
        MyTrack track = controller.getMixer().getCurrentTrack();
        if (track == null) {
            return new int[]{ToneRange.getLowestMidi(), ToneRange.getHighestMidi()};
        }
        int dispOff = track.getDisplayOffset();
        int chan = track.getCurrentChannel();
        int prog = SoundWithMidi.getInstrumentInChannel(chan);
        int lo = Math.max(InstrumentRange.getLowest(prog) + dispOff, ToneRange.getLowestMidi());
        int hi = Math.min(InstrumentRange.getHighest(prog) + dispOff, ToneRange.getHighestMidi());
        return new int[]{lo, hi};
    }

    /**
     * [CA] Com {@link #placeTonalContext(int, int, int)}, però amb el rang
     * visual de l'instrument principal.
     * <p>
     * [EN] Like {@link #placeTonalContext(int, int, int)}, but using the lead
     * instrument's visual range.
     *
     * @param key [CA] nota MIDI de la tònica / [EN] MIDI note of the tonic
     */
    public void placeTonalContext(int key) {
        int[] r = getLeadInstrumentVisualRange();
        placeTonalContext(key, r[0], r[1]);
    }

    /**
     * [CA] Col·loca l'escala menor natural ascendent a partir de midiKey.
     * [EN] Places the ascending natural minor scale starting on midiKey.
     */
    public void placeScaleUpMinor(int midiKey, int ncols, boolean mutted) {
        int[] relativeScale = new int[]{0, 2, 3, 5, 7, 8, 10, 12};
        for (int i = 0; i < 8; i++) {
            this.placeNote(relativeScale[i] + midiKey, ncols, mutted);
        }
    }

    /**
     * [CA] Col·loca l'escala menor natural descendent a partir de midiKey.
     * [EN] Places the descending natural minor scale starting on midiKey.
     */
    public void placeScaleDownMinor(int midiKey, int ncols, boolean mutted) {
        int[] relativeScale = new int[]{12, 10, 8, 7, 5, 3, 2, 0};
        for (int i = 0; i < 8; i++) {
            this.placeNote(relativeScale[i] + midiKey, ncols, mutted);
        }
    }

    /**
     * [CA] Col·loca el context tonal menor: progressió i-iv-V-i, acord tònica menor,
     * escala ascendent i descendent i nota de pedal.
     * [EN] Places the minor tonal context: i-iv-V-i progression, tonic minor chord,
     * ascending and descending minor scale, and pedal note.
     */
    public void placeTonalContextMinor(int midiKey) {
        int[] r = getLeadInstrumentVisualRange();
        placeTonalContextMinor(midiKey, r[0], r[1]);
    }

    public void placeTonalContextMinor(int midiKey, int lowest, int highest) {
        if (midiKey < lowest)      midiKey += 12;
        if (midiKey + 12 > highest) midiKey -= 12;
        // i  iv  V  i  (acords menors excepte V major)
        Chord ci  = new Chord(0,  new int[]{0, 3, 7},  midiKey, "");
        Chord civ = new Chord(5,  new int[]{0, 3, 7},  midiKey, "");
        Chord cV  = new Chord(7,  new int[]{0, 4, 7},  midiKey, "");
        Chord ci2 = new Chord(0,  new int[]{0, 3, 7},  midiKey, "");
        placeChord(ci,  ONE_BEAT,     false);
        placeChord(civ, ONE_BEAT,     false);
        placeChord(cV,  ONE_BEAT,     false);
        placeChord(ci2, ONE_BEAT,     false);
        // Tònica menor sostinguda
        Chord tonalityChord = new Chord(0, new int[]{-12, 0, 3, 7}, midiKey, "");
        placeChord(tonalityChord, ONE_BAR, false);
        // Escala ascendent i descendent
        placeScaleUpMinor(midiKey,   HALF_BEAT, false);
        placeScaleDownMinor(midiKey, HALF_BEAT, false);
        // Pedal al baix
        placeSustained(midiKey - 24, true);
    }
    
    /**
     * Places the required elements to set up a tonal context, updating the
     * currentWriteCol.
     *
     * @param midiKey [CA] nota MIDI de la tònica / [EN] MIDI note of the tonic
     * @param lowest  [CA] nota MIDI més greu admesa / [EN] lowest MIDI note allowed
     * @param highest [CA] nota MIDI més aguda admesa / [EN] highest MIDI note allowed
     */
    public void placeTonalContext(int midiKey,int lowest,int highest) {
        Integer[] rootProgression = new Integer[]{0, 5, 7, 0};
        if (midiKey<lowest) midiKey+=12;
        if (midiKey+12>highest) midiKey-=12;
        DiatonicChordProgression progression
                = new DiatonicChordProgression(midiKey, rootProgression, Triad.ROOT_POSITION);
        placeProgression(progression, ONE_BEAT, false);
        Chord tonalityChord = new Chord(0, new int[]{-12, 0, 7}, midiKey, "");
        placeChord(tonalityChord, ONE_BAR, false);
        placeScaleUp(midiKey, HALF_BEAT, false);
        placeScaleDown(midiKey, HALF_BEAT, false);
//        skipCols(3 * ONE_BEAT);
        placeSustained(midiKey - 24, true);
    }
}
