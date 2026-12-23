/*
 * PolyForm Noncommercial License 1.0.0
 * Copyright (c) 2024-2026 Pau Bofill. Powered by Claude AI.
 * Full license / Llicència completa: LICENSE (project root / arrel del projecte)
 */
package dodecagraphone.model.component;

import dodecagraphone.ui.DrawKit;
import dodecagraphone.MyController;
import dodecagraphone.model.ToneRange;
import dodecagraphone.model.mixer.MyTrack;
import dodecagraphone.ui.Settings;
import java.awt.Color;
import java.util.LinkedList;

/**
 * [CA] Cel·la elemental de la graella de partitura ({@link MyGridScore}).
 * Correspon a una nota MIDI (fila) i un instant de temps (columna). Suporta
 * polifonia a través de la llista de {@link SubSquare}, on cada SubSquare
 * representa una nota independent (canal, track, velocitat, visibilitat,
 * silenciament, lligadura i puntet).
 * <p>
 * [EN] Elementary cell of the score grid ({@link MyGridScore}). Corresponds
 * to a MIDI note (row) and a time instant (column). Supports polyphony
 * through the list of {@link SubSquare}, where each SubSquare represents an
 * independent note (channel, track, velocity, visibility, muting, tie and
 * dotted flag).
 *
 * @author Pau Bofill
 * @author Claude IA
 * @version 5.0
 */
public class MyGridSquare extends MyComponent {

    public class SubSquare {
        private int channel;
        private int track;
        private MyGridSquare square; // La Square que conté la SubSquare
        private int velocity; // Només s'utilitza en partitures llegides de fitxer. Altrament s'utilitza track.getVelocity() (cfr. MyXilokey::play())
        private boolean is_playing;
        private boolean is_audible;
        private boolean is_linked;
        private boolean is_visible;
        private boolean is_dotted;
        /** true = primera square d'una nota (o nota solitària); false = continuació (lligada). Usat pel tremolo. */
        private boolean isFirstSquareOfNote = true;

        private SubSquare(int channel, int track, MyGridSquare sq, int volume, boolean is_visible, boolean is_mutted, boolean is_linked, boolean is_dotted) {
            this.channel = channel;
            this.track = track;
            this.square = sq;
            this.velocity = volume;
            this.is_visible = is_visible;
            this.is_audible = !is_mutted;
            this.is_linked = is_linked;
            this.is_playing = false;
            this.is_dotted = is_dotted;
            // Continuacions (is_linked=true) no són el primer square d'una nota
            this.isFirstSquareOfNote = !is_linked;
        }

        public MyGridSquare getSquare() {
            return square;
        }

        public boolean isLinked() {
            return is_linked;
        }

        public boolean isFirstSquareOfNote() { return isFirstSquareOfNote; }
        public void setFirstSquareOfNote(boolean v) { isFirstSquareOfNote = v; }

        public boolean isDotted() { return is_dotted; }
        public boolean isStoredVisible() { return is_visible; }
        public boolean isStoredMuted() { return !is_audible; }

        public boolean isAudible() {
            return is_audible && controller.getMixer().isTrackAudible(track);
        }

        public boolean isVisible() {
            return is_visible && controller.getMixer().isTrackVisible(track);
        }

//        public boolean isDotted() {
//            return controller.getMixer().isCurrentTrackDotted();
//        }
//
        public boolean trackIsCurrent(){
            return (this.track == controller.getMixer().getCurrentTrackId());
        }

        public int getChannel() {
            return channel;
        }

        public int getTrack() {
            return track;
        }

        public int getVelocity() {
            return velocity;
        }
        
        @Override
        public int hashCode() {
            int hash = 3;
            hash = 73 * hash + this.channel;
            hash = 73 * hash + this.track;
            hash = 73 * hash + this.square.hashCode();
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (obj == null) {
                return false;
            }
            if (getClass() != obj.getClass()) {
                return false;
            }
            final SubSquare other = (SubSquare) obj;
            if (this.channel != other.channel) {
                return false;
            }
            if (!this.square.equals(other.square)) {
                return false;
            }
            return this.track == other.track;
        }
        
    }

    private MyGridScore gridScore;
    private int midi;
    public int scoreRow, scoreCol;
    private Color color;
    private Color color_on;
    private Color color_off;
    private Color color_playing;
    private boolean sq_is_visible;
    private boolean sq_is_dotted;
    private boolean sq_is_audible;
    /**
     * [CA] Cert si TOTS els tracks visibles d'aquesta cel·la tenen la nota
     * enllaçada. És un AND, no l'estat del track actual, i és un valor calculat
     * a {@link #updateState()}, o sigui que pot estar caducat entre repintats.
     * <b>No</b> el facis servir per decidir si cal enllaçar una nota: usa
     * {@code MyController.isCurrentTrackNoteLinked(sq)}, que mira {@code poliNotes}
     * del track actual sense cau.
     * <p>
     * [EN] True if ALL visible tracks in this cell have their note linked. It is
     * an AND, not the current track's state, and it is computed in
     * {@link #updateState()}, so it can be stale between repaints. Do <b>not</b>
     * use it to decide whether to link a note: use
     * {@code MyController.isCurrentTrackNoteLinked(sq)}, which reads the current
     * track's {@code poliNotes} with no caching.
     */
    private boolean sq_is_linked;
    private boolean sq_is_empty;
    private int are_playing;
    private LinkedList<SubSquare> poliNotes;
    
    /**
     * [CA] Crea una cel·la de la graella de partitura a la posició indicada.
     * <p>
     * [EN] Creates a score grid cell at the given position.
     *
     * @param firstCol [CA] columna de partitura / [EN] score column
     * @param firstRow [CA] fila de partitura / [EN] score row
     * @param nCols    [CA] amplada en columnes / [EN] width in columns
     * @param nRows    [CA] alçada en files / [EN] height in rows
     * @param parent   [CA] component pare / [EN] parent component
     * @param contr    [CA] controlador principal / [EN] main controller
     * @param score    [CA] graella de partitura a la qual pertany /
     *                 [EN] score grid this cell belongs to
     * @param cam      [CA] càmera (viewport) / [EN] camera (viewport)
     */
    public MyGridSquare(int firstCol, int firstRow, int nCols, int nRows, MyComponent parent, MyController contr, MyGridScore score, MyCamera cam) {
        super(firstCol, firstRow, nCols, nRows, parent, contr);
//        System.out.println("MyGridSquare::MyGridSquare: nRows = "+nRows);
        this.scoreCol = firstCol;
        this.scoreRow = firstRow;
        this.gridScore = score;
        this.sq_is_dotted = false;
        this.sq_is_visible = false;
        this.sq_is_audible = false;
        this.sq_is_linked = false;
        this.sq_is_empty = true;
        this.are_playing = 0;
        this.midi = ToneRange.getHighestMidi() - firstRow;
        this.color_on = DrawKit.aparencaDeNota(this.midi);
        this.color_off = DrawKit.aparencaDePauta(this.midi);
        this.color_playing = DrawKit.aparencaDeNotaQueSona(this.midi);
        this.color = color_off;
        this.width = Settings.getColWidth()*nCols;
        this.height = Settings.getRowHeight()*nRows;
        this.poliNotes = new LinkedList<>();
    }
    /**
     * Updates values of the transposed square.
     *
     * @param sq The original square being transposed.
     * @param row The new row after transposition.
     * @param col The new column after transposition.
     */
    public void transposedSquare(MyGridSquare sq, int row, int col) {
        this.gridScore = sq.gridScore;
        this.scoreRow = row;
        this.scoreCol = col;
        this.sq_is_dotted = sq.sq_is_dotted;
        this.sq_is_visible = sq.sq_is_visible;
        this.sq_is_audible = sq.sq_is_audible;
        this.sq_is_linked = sq.sq_is_linked;
        this.sq_is_empty = sq.sq_is_empty;
        this.are_playing = sq.are_playing;
        this.midi = ToneRange.getHighestMidi() - row;
        this.color_on = DrawKit.aparencaDeNota(this.midi);
        this.color_off = DrawKit.aparencaDePauta(this.midi);
        this.color_playing = DrawKit.aparencaDeNotaQueSona(this.midi);
        this.color = this.isSqVisible() ? this.color_on : this.color_off;
        this.width = sq.width;
        this.height = sq.height;
        this.poliNotes = new LinkedList<>(sq.poliNotes);
    }

    private boolean allVisibleTracksAreLinked(){
        boolean allLinked = true;
        for (SubSquare nt:this.poliNotes){
            if (this.controller.getMixer().isTrackVisible(nt.track)){
                if (!nt.is_linked){
                   allLinked = false;
                   break;
                }
            }
        }
        return allLinked;
    }
    
    private boolean currentTrackIsDotted(){
        boolean dotted = false;
        if (this.controller.getMixer().getCurrentTrack() != null){
        dotted = this.controller.getMixer().getCurrentTrack().isDotted();
        int trId = this.controller.getMixer().getCurrentTrackId();
        boolean isTrackVisible = this.controller.getMixer().isTrackVisible(trId);
        boolean trackNoteIsDotted = false;
        for (SubSquare nt:this.poliNotes){
            if (nt.track == trId)
                if (!nt.is_linked && isTrackVisible){
                    trackNoteIsDotted = true;
                    break;
            }
        }
        dotted = dotted && trackNoteIsDotted;
        }
////        dotted = dotted && poliNotes.stream().anyMatch(SubSquare::isDotted);
        return dotted;
    }
    
    public void updateState() {
        this.sq_is_dotted = currentTrackIsDotted();
//        this.sq_is_dotted = poliNotes.stream().anyMatch(SubSquare::isDotted);
//        this.sq_is_dotted = this.sq_is_dotted && poliNotes.stream().anyMatch(SubSquare::trackIsCurrent);
        this.sq_is_visible = poliNotes.stream().anyMatch(SubSquare::isVisible);
        this.sq_is_audible = poliNotes.stream().anyMatch(SubSquare::isAudible);
        this.sq_is_linked = allVisibleTracksAreLinked(); // poliNotes.stream().anyMatch(SubSquare::isLinked);
        this.sq_is_empty = poliNotes.isEmpty();
        if (this.sq_is_visible){
            this.color = color_on;
        }
        else {
            this.color = color_off;
        }
    }

    public boolean isEmpty(){
        return this.sq_is_empty;
    }
        
    /**
     * [CA] Afegeix una nota a la cel·la. La identitat d'un {@code SubSquare} és
     * {@code (canal, track, square)}: si el track ja hi té nota, <b>es conserva
     * la que hi ha</b> (amb el seu estat d'enllaç) i no se n'afegeix cap altra.
     * Permetre duplicats trencava {@code linkNote} ({@code indexOf}, n'enllaçava
     * només una) i {@code removeNote} ({@code lastIndexOf}, n'esborrava només una).
     * <p>
     * [EN] Adds a note to the cell. A {@code SubSquare}'s identity is
     * {@code (channel, track, square)}: if the track already has a note here,
     * <b>the existing one is kept</b> (with its link state) and no second one is
     * added. Allowing duplicates broke {@code linkNote} ({@code indexOf}, linking
     * only one) and {@code removeNote} ({@code lastIndexOf}, deleting only one).
     *
     * @param channel    [CA] canal MIDI / [EN] MIDI channel
     * @param track      [CA] id del track / [EN] track id
     * @param volume     [CA] velocity / [EN] velocity
     * @param is_visible [CA] visible / [EN] visible
     * @param is_mutted  [CA] silenciada / [EN] muted
     * @param is_linked  [CA] continuació de la nota anterior / [EN] continuation of the previous note
     * @param is_dotted  [CA] puntejada / [EN] dotted
     */
    public void addNote(int channel, int track, int volume, boolean is_visible, boolean is_mutted, boolean is_linked, boolean is_dotted) {
        SubSquare note = new SubSquare(channel, track, this, volume, is_visible, is_mutted, is_linked, is_dotted);
        // La identitat d'un SubSquare és (canal, track, square): un track només
        // pot tenir una nota en una cel·la. Afegir-ne una segona deixava la
        // cel·la amb dues entrades del mateix track, i llavors linkNote
        // (indexOf) només n'enllaçava una i removeNote (lastIndexOf) només
        // n'esborrava una: la nota curta que hi havia a sota sobrevivia a la
        // llarga que se li superposava, i la cel·la seguia dibuixant un cap.
        // Si ja hi és, es conserva la que hi ha (amb el seu estat d'enllaç).
        if (this.poliNotes.contains(note)) {
            updateState();
            return;
        }
        this.poliNotes.add(note);
        updateState();
    }

    public SubSquare removeNote(int channel, int track) {
        SubSquare note = new SubSquare(channel, track, this, 0, false, false, false, false);
        int pos = poliNotes.lastIndexOf(note);
        if (pos == -1) {
            return null;
        }
        SubSquare removed = poliNotes.remove(pos);
        updateState();
        return removed;
    }

    public void checkNPlay() {
        MyXiloKey xiloKey = this.controller.getKeyboard().getKey(scoreRow);
        if (this.isSqAudible()) {
            // Les notes que s'han acabat s'aturen encara que una altra pista mantingui la
            // tecla: si no, la melodia s'allargava fins al final de l'acord.
            java.util.Set<Integer> acabats = xiloKey.getActiveChannels();
            for (SubSquare note : this.poliNotes) {
                if (note.isAudible()) acabats.remove(note.channel);
            }
            for (int chan : acabats) xiloKey.stop(chan);
            boolean esVeu = false;      // hi sona alguna nota d'una pista visible
            for (SubSquare note : this.poliNotes) {
                int chan = note.channel;
                int velocity;
                int trackId = note.track;
                MyTrack tr = this.controller.getMixer().getTrackFromId(trackId);
                if (tr.isKeepNoteVelocity()) {
                    velocity = note.velocity;
                } else {
                    velocity = tr.getVelocity();
                }
                if (note.isAudible()) {
                    if (!note.isLinked()) {
//                        System.out.println("   MyGridSquare::checkNPlay: stop "+chan+" col "+this.parentFirstCol);
                        xiloKey.stop(chan);
                        this.are_playing--;
                    }
                    if (!xiloKey.isPlaying(chan)) {
                        int realMidi;
                        if (chan == 9) {
                            realMidi = ToneRange.getDrumMidi(scoreRow);
                            if (realMidi < 0) continue;
                        } else {
                            int displayOffset = tr.getDisplayOffset();
                            realMidi = ToneRange.keyIdToMidi(scoreRow) - displayOffset;
                        }
                        xiloKey.playWithMidi(realMidi, chan, velocity);
//                        System.out.println("MyGridSquare::checkNPlay():channel,instr "+chan+" "+SoundWithMidi.getInstrumentInChannel(chan));
                        this.are_playing++;
                    }
                    if (note.isVisible()) {
                        esVeu = true;
                        this.color = color_playing;
                    }
                }
            }
            xiloKey.ilumina(esVeu);
        } else {
            int count = xiloKey.stopAllChannels();
            this.are_playing -= count;
            if (this.are_playing == 0) {
                this.color = this.color_off;
            }
        }
        if (super.parentFirstCol > 0) {
            MyGridSquare sq = this.gridScore.getGridSquare(super.parentFirstRow, super.parentFirstCol - 1);
            if (sq != null) {
                sq.updateColor(); // At this moment currentCol has already been updated, so we stop col-1.                        }
            }
        }
    }

    /** [CA] Torna a calcular els colors guardats de la cel·la (després d'un canvi de tema). */
    public void refreshAppearance() {
        this.color_on = DrawKit.aparencaDeNota(this.midi);
        this.color_off = DrawKit.aparencaDePauta(this.midi);
        this.color_playing = DrawKit.aparencaDeNotaQueSona(this.midi);
        this.color = this.isSqVisible() ? this.color_on : this.color_off;
    }

    public void updateColor() {
        if (this.isSqVisible()) {
            this.color = color_on;
        } else {
            this.color = color_off;
        }
    }

    /**
     * Stops all notes currently playing in this grid square and updates the
     * color.
     */
    public void stop() {
        if (this.are_playing > 0) {
            MyXiloKey xiloKey = this.controller.getKeyboard().getKey(scoreRow);
            for (SubSquare note : this.poliNotes) {
                if (note.isAudible()) {
                    xiloKey.stop(note.channel);
                }
            }
            this.are_playing = 0;
            this.color = this.isSqVisible() ? this.color_on : this.color_off;
        }
    }

    public LinkedList<SubSquare> getPoliNotes() {
        return poliNotes;
    }

    public int getScoreRow() {
        return scoreRow;
    }

    public int getScoreCol() {
        return scoreCol;
    }

    public Color getColor() {
        return color;
    }


//    @Override
//    public void draw(Graphics2D g) {
//        if (once) {
//            if (Settings.SHOW_DRAW_HIERARCHY) {
//                Utilities.printOutWithPriority(5, "MyGridSquare::draw()");
//            }
//        }
//        once = false;
////        if (scoreRow == 0 && scoreCol >= 0 && scoreCol < 4) {
////            System.out.println("MyGridSquare::draw grid[" + scoreRow + "][" + scoreCol + "] = " + this.midi + " (" + isSqVisible() + ") "
////                    + this.controller.getAllPurposeScore().getCurrentCol());
////        }
//        int screenX = (int) Math.round(gridScore.getOffScreenScreenX(scoreCol));
//        int screenY = (int) Math.round(gridScore.getOffScreenScreenY(scoreRow*Settings.getnRowsSquare()));
//        // this.width = Settings.getColWidth() * nCols;
//        //double h = this.height;
//        int wdth = (int) Math.ceil(Settings.getSquareWidth()); // getComponentWidth();
//        int hght = (int) Math.ceil(Settings.getSquareWidth()); // getComponentHeight();
//        //System.out.println("MyGridSquare::Draw: hght = "+(int) hght);
//        if (scoreRow == 0) {
//            Utilities.printOutWithPriority(30, "   MyGridSquare::draw col, screenX = " + scoreCol + ", " + (int) screenX);
//        }
//        g.setColor(getPlatformColor(this.color));
//        g.fillRect((int) screenX, (int) screenY, (int) wdth, (int) hght);
//        if (this != null) {
//            this.updateState();
//            if (this.isSqVisible()) {
//                if (!this.isSqAudible() && Settings.isShowMutted()) {
//                    g.setColor(getPlatformColor(Color.gridSquareFontColor(this.midi)));
//                    g.drawString("X", (int) screenX, (int) (screenY + hght));
//                }
//                if (gridScore.isShowNoteNames() && !this.sq_is_linked) {
//                    g.setColor(getPlatformColor(this.color));
//                    g.fillRect((int) screenX, (int) screenY, (int) wdth, (int) hght);
//                    String name;
//                    name = ToneRange.getNoteName(midi, gridScore.getMidiKey());
//                    name = name.substring(0, name.length() - 1);
//                    name = "" + scoreCol;
//                    g.setColor(getPlatformColor(Color.gridSquareFontColor(this.midi)));
//                    g.drawString(name, (int) (screenX + width / 3), (int) (screenY + hght * 0.8));
//                    // System.out.println("MyGridSquare::draw() name = " + name);
//                }
//                if (this.isSqDotted() && !this.sq_is_linked) {
//                    g.setColor(getPlatformColor(Color.BLACK));
//                    g.fillRect((int) screenX, (int) screenY, (int) hght, (int) hght);
//                    if (gridScore.isShowNoteNames()) {
//                        String name;
//                        name = ToneRange.getNoteName(midi, gridScore.getMidiKey());
//                        name = name.substring(0, name.length() - 1);
//                        g.setColor(getPlatformColor(Color.WHITE));
//                        g.drawString(name, (int) (screenX + width / 3), (int) (screenY + hght));
//                    }
//                }
//            }
//        }
//        Stroke stroke = g.getStroke();
//        Stroke dashed = new BasicStroke((float) 0.5, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{5, 3}, 0);//15,3
//        g.setStroke(dashed);
//        g.setStroke(new BasicStroke((float) 0.2));
//        g.setColor(java.awt.Color.GRAY);
//        g.drawLine((int) screenX, (int) screenY, (int) (screenX + wdth), (int) screenY);
//        g.setStroke(stroke);
//    }
//    
    public void setLinked(boolean is_linked) {
        this.sq_is_linked = is_linked;
    }

    public boolean isSqDotted(){
        updateState();
        return sq_is_dotted;
    }
    
    public boolean isSqVisible() {
        updateState();
        return sq_is_visible;
    }

    public void setSqVisible(boolean visible){
        sq_is_visible = visible;
    }
    
    public boolean isSq_is_visible() {
        return sq_is_visible;
    }

    public boolean isSq_is_dotted() {
        return sq_is_dotted;
    }

    public boolean isSq_is_audible() {
        return sq_is_audible;
    }

    public boolean isSq_is_linked() {
        return sq_is_linked;
    }

    public boolean isSq_is_empty() {
        return sq_is_empty;
    }
    
    

    public boolean isSqAudible() {
        updateState();
        return sq_is_audible;
    }

    public int getMidi() {
        return midi;
    }

    /**
     * Updates the strip color of the square based on the provided color. If the
     * square is visible, its off color is updated.
     *
     * @param color The new strip color.
     */
    public void updateStrip(Color color) {
        this.color_off = color;
        if (!this.isSqVisible()) {
            this.color = this.color_off;
        } else {
            this.color = this.color_on;
        }
    }

    /**
     * Unlinks a specific note (SubSquare) in this grid square.
     *
     * @param channel The MIDI channel of the note.
     * @param track The track associated with the note.
     * @param volume The velocity of the note.
     * @param is_visible [CA] visible / [EN] visible
     * @param is_dotted [CA] puntejada / [EN] dotted
     * @param is_mutted Whether the note is muted.
     * @param is_linked Whether the note is linked.
     */
    public void unlinkNote(int channel, int track, int volume, boolean is_visible, boolean is_mutted, boolean is_linked, boolean is_dotted) {
        SubSquare note = new SubSquare(channel, track, this, volume, is_visible, is_mutted, is_linked, is_dotted);
        int pos = this.poliNotes.indexOf(note);
        if (pos >= 0) {
            this.poliNotes.get(pos).is_linked = false;
        }
        updateState();
    }

    /**
     * Links a specific note (SubSquare) in this grid square.
     *
     * @param channel The MIDI channel of the note.
     * @param track The track associated with the note.
     * @param volume The velocity of the note.
     * @param is_visible [CA] visible / [EN] visible
     * @param is_dotted [CA] puntejada / [EN] dotted
     * @param is_mutted Whether the note is muted.
     * @param is_linked Whether the note is linked.
     */
    public void linkNote(int channel, int track, int volume, boolean is_visible, boolean is_mutted, boolean is_linked, boolean is_dotted) {
        SubSquare note = new SubSquare(channel, track, this, volume, is_visible, is_mutted, is_linked, is_dotted);
        int pos = this.poliNotes.indexOf(note);
        if (pos >= 0) {
            this.poliNotes.get(pos).is_linked = true;
        }
        updateState();
    }

    public MyGridSquare next(){
        return this.controller.getAllPurposeScore().getGridSquare(this.getScoreRow(),this.getScoreCol()+1);
    }
    
    ///** Deprecated */
//    public boolean toggle() {        
//        boolean added;
//        if (this.isSqVisible()) {
//            MyTrack tr = this.controller.getMixer().getCurrentTrack();
//            tr.oneNoteLess();
//            this.removeNote(this.controller.getMixer().getCurrentChannelOfCurrentTrack(), this.controller.getMixer().getCurrentTrackId());
//            added = false;
//        } else {
//            MyTrack tr = this.controller.getMixer().getCurrentTrack();
//            tr.oneNoteMore();
//            if (this == null)
//            this.addNote(this.controller.getMixer().getCurrentChannelOfCurrentTrack(), this.controller.getMixer().getCurrentTrackId(),
//                    this.controller.getMixer().getCurrentTrack().getVelocity(), true, false, true,
//                    this.controller.getMixer().getCurrentTrack().isDotted());
//            added = true;
//        }
//        updateState();
//        return added;
//    }
    public int getnNotes(){
        return this.poliNotes.size();
    }
    
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        final MyGridSquare other = (MyGridSquare) obj;
        if (this.scoreCol != other.scoreCol) {
            return false;
        }
        if (this.scoreRow != other.scoreRow) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = 47 * hash + this.scoreRow;
        hash = 47 * hash + this.scoreCol;
        return hash;
    }
        
}