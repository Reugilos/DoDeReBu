/*
 * PolyForm Noncommercial License 1.0.0
 * Copyright (c) 2024-2026 Pau Bofill. Powered by Claude AI.
 * Full license / Llicència completa: LICENSE (project root / arrel del projecte)
 */
package dodecagraphone.model.component;

import dodecagraphone.MyController;
import dodecagraphone.ui.I18n;
import dodecagraphone.ui.MyDialogs;
import dodecagraphone.ui.DrawKit;
import dodecagraphone.ui.Settings;
import dodecagraphone.ui.Utilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * [CA] Franja horitzontal a sota de la partitura que fa scroll juntament amb
 * el grid, reservada per a la lletra de la cançó. Utilitza el mateix mecanisme
 * de buffer offscreen que {@link MyChordSymbolLine}: el contingut complet es
 * pre-renderitza en un {@link java.awt.image.BufferedImage} i la porció visible
 * s'extreu a cada frame amb {@link MyCamera.ViewWindow}. Suporta edició inline
 * (mode {@code editMode}) amb cursor de text i navegació per tecles, i una
 * selecció pròpia de rangs de paraules (Ctrl + arrossegar) per al
 * porta-retalls de la lletra.
 * <p>
 * [EN] Horizontal strip below the score that scrolls in sync with the grid,
 * reserved for song lyrics. Uses the same offscreen buffer mechanism as
 * {@link MyChordSymbolLine}: the full content is pre-rendered into a
 * {@link java.awt.image.BufferedImage} and the visible slice is extracted each
 * frame with {@link MyCamera.ViewWindow}. Supports inline editing (
 * {@code editMode}) with a text cursor and keyboard navigation, and a
 * selection of its own over word ranges (Ctrl + drag) for the lyrics
 * clipboard.
 *
 * @author Pau Bofill
 * @author Claude IA
 * @version 5.0
 */
public class MyLyrics extends MyComponent {

    private final MyGridScore score;
    private BufferedImage offscreenImage;
    private Graphics2D offscreenGraphics;

    /**
     * All lyrics segments, grouped by track ID.
     * Key = track ID, Value = list of segments for that track.
     */
    private final Map<Integer, List<LyricSegment>> lyricsByTrack = new HashMap<>();

    /** Track whose lyrics are currently displayed in the offscreen buffer. */
    private int displayTrackId = 0;

    // ---- estrofes ----
    /**
     * [CA] A cada pista hi ha tantes estrofes com calgui. Es desen al mateix mapa que sempre, amb
     * una clau que porta la pista i l'estrofa: la de l'estrofa 1 és l'id de la pista, i per això
     * el codi que només coneix pistes (undo, porta-retalls) segueix funcionant.
     * [EN] Each track holds as many verses as needed, in the same map, under a key made of track
     * and verse. Verse 1's key is the plain track id, so code that only knows tracks still works.
     */
    private static final int PAS_ESTROFA = 100000;

    public static int clau(int pista, int estrofa) { return pista + (estrofa - 1) * PAS_ESTROFA; }
    public static int pistaDe(int clau)   { return clau % PAS_ESTROFA; }
    public static int estrofaDe(int clau) { return clau / PAS_ESTROFA + 1; }

    /** [CA] L'estrofa que ha triat l'usuari. / [EN] The verse chosen by the user. */
    private int estrofa = 1;
    /** [CA] La volta que sona mentre es reprodueix; 0 si no es reprodueix. / [EN] Pass being played, or 0. */
    private volatile int voltaQueSona = 0;

    /** [CA] L'estrofa que es veu ara. / [EN] The verse on display. */
    public int getEstrofa() { return voltaQueSona > 0 ? voltaQueSona : estrofa; }

    /** [CA] La que ha triat l'usuari, soni el que soni. / [EN] The user's choice, whatever is playing. */
    public int getEstrofaTriada() { return estrofa; }

    public void setEstrofa(int v) {
        if (editMode) exitEditMode();
        clearSelection();
        estrofa = Math.max(1, v);
        redibuixa();
    }

    /** [CA] El reproductor diu a quina volta és; 0 en acabar. / [EN] Set by the player; 0 when it ends. */
    public void setVoltaQueSona(int v) {
        if (v == voltaQueSona) return;
        boolean canvia = getEstrofa() != (v > 0 ? v : estrofa);
        voltaQueSona = v;
        if (canvia) redibuixa();
    }

    private void redibuixa() {
        if (offscreenGraphics != null) { needsDrawing = true; drawFullLyricsInOffscreen(); }
    }

    /** [CA] La clau del que es veu: pista i estrofa. / [EN] Key of what is on display. */
    private int clauVista() { return clau(displayTrackId, getEstrofa()); }

    /** [CA] Quantes estrofes té una pista. / [EN] Number of verses of a track. */
    public int nombreEstrofes(int pista) {
        int n = 0;
        for (Map.Entry<Integer, List<LyricSegment>> e : lyricsByTrack.entrySet()) {
            if (pistaDe(e.getKey()) == pista && !e.getValue().isEmpty()) n = Math.max(n, estrofaDe(e.getKey()));
        }
        return n;
    }

    /** [CA] Estrofa → columnes amb síl·laba. / [EN] Verse → columns holding a syllable. */
    public Map<Integer, java.util.TreeSet<Integer>> columnesPerEstrofa(int pista) {
        Map<Integer, java.util.TreeSet<Integer>> r = new java.util.TreeMap<>();
        for (Map.Entry<Integer, List<LyricSegment>> e : lyricsByTrack.entrySet()) {
            if (pistaDe(e.getKey()) != pista || e.getValue().isEmpty()) continue;
            java.util.TreeSet<Integer> c = r.computeIfAbsent(estrofaDe(e.getKey()), k -> new java.util.TreeSet<>());
            for (LyricSegment s : e.getValue()) c.add(s.col);
        }
        return r;
    }

    /** [CA] Les síl·labes que es veuen: les de l'estrofa actual (propies) i, amb repeticions, les
     *  dels trossos que es canten igual a cada volta. / [EN] Visible syllables: own and shared. */
    private List<LyricSegment> visibles(boolean propies) {
        List<LyricSegment> own = new ArrayList<>(lyricsByTrack.getOrDefault(clauVista(), new ArrayList<>()));
        if (propies) return own;
        List<LyricSegment> r = new ArrayList<>();
        dodecagraphone.model.RepeatPlan pla = controller.getRepeatPlan();
        if (pla == null) return r;
        int v = getEstrofa();
        for (dodecagraphone.model.RepeatPlan.Tros t : pla.escrits(v, columnesPerEstrofa(displayTrackId))) {
            if (t.estrofa == v || t.estrofa == 0) continue;
            for (LyricSegment s : lyricsByTrack.getOrDefault(clau(displayTrackId, t.estrofa), new ArrayList<>())) {
                if (s.col >= t.ini && s.col < t.fi && s.col != (editMode ? editCursorCol : -1)) r.add(s);
            }
        }
        return r;
    }

    // ---- inline edit mode state ----
    private boolean      editMode          = false;
    /**
     * [CA] Cert quan el buffer d'edició s'ha carregat a partir d'un segment que
     * ja existia. Serveix per detectar que esborrar-lo del tot (commit amb text
     * buit) també és un canvi que s'ha de desar.
     * <p>
     * [EN] True when the edit buffer was loaded from an already existing
     * segment. Used to detect that clearing it entirely (committing empty text)
     * is also a change that needs saving.
     */
    private boolean      editLoadedExisting = false;
    private int          editCursorCol     = 0;
    private int          editTrack         = 0;
    private StringBuilder editBuffer       = new StringBuilder();
    /** Character position of the cursor within editBuffer (0 = before first char). */
    private int          editCursorCharPos = 0;
    /** Row (0/1/2) currently assigned to the text being typed. */
    private int          previewRow        = 1;
    private volatile boolean needsDrawing  = true;

    /**
     * [CA] Crea la franja de lletra associada a la partitura indicada.
     * <p>
     * [EN] Creates the lyrics strip associated with the given score.
     *
     * @param firstCol [CA] columna dins del pare (càmera) / [EN] col within parent (camera)
     * @param firstRow [CA] fila dins del pare (càmera) / [EN] row within parent (camera)
     * @param nCols    [CA] nombre de columnes / [EN] number of columns
     * @param nRows    [CA] nombre de files (= Settings.getnRowsLyrics()) /
     *                 [EN] number of rows (= Settings.getnRowsLyrics())
     * @param parent   [CA] component pare (càmera) / [EN] parent component (camera)
     * @param contr    [CA] controlador principal / [EN] controller
     * @param score    [CA] graella de partitura (per a currentCol i info de compàs) /
     *                 [EN] the grid score (used for currentCol, beat/measure info)
     */
    public MyLyrics(int firstCol, int firstRow, int nCols, int nRows,
                    MyComponent parent, MyController contr, MyGridScore score) {
        super(firstCol, firstRow, nCols, nRows, parent, contr);
        this.score = score;
    }

    // -------------------------------------------------------------------------
    // Hit-testing and editing
    // -------------------------------------------------------------------------

    /**
     * Returns the exact score column corresponding to the screen position
     * (screenX, screenY), or -1 if the position is outside the lyrics strip.
     *
     * @param screenX  screen X in panel coordinates
     * @param screenY  screen Y in panel coordinates
     * @return column index or -1
     */
    public int whichCol(double screenX, double screenY) {
        if (this.contains(screenX, screenY)) {
            boolean left = !score.isUseScreenKeyboardRight();
            int col;
            if (left) {
                // La mateixa finestra que dibuixa (també amb fit anacrusis).
                col = (int) Math.floor(controller.getCam().getViewWindow().screenXToCol(screenX));
            } else {
                col = controller.getAllPurposeScore().getCol(screenX);
            }
            col = Math.max(0, Math.min(col, score.getNumCols() - 1));
            return col;
        }
        return -1;
    }

    /**
     * Opens an input dialog to enter or edit the lyric at a column.
     * Returns null if the user cancels, an empty string to signal deletion,
     * or the new text otherwise.
     *
     * @param oldText  current lyric (may be null)
     * @return new text, "" (delete), or null (cancel)
     */
    public String enterLyrics(String oldText) {
        String defStr = (oldText != null) ? oldText : "";
        String input = MyDialogs.mostraInputDialog(
                I18n.t("myLyrics.enterLyrics.prompt"),
                I18n.t("myLyrics.enterLyrics.title"),
                defStr);
        if (input == null) {
            return null; // cancel·lat
        }
        return input.trim(); // "" = esborrar, text = nou valor
    }

    // -------------------------------------------------------------------------
    // Public lyrics API
    // -------------------------------------------------------------------------

    /** Returns the full lyrics map (track → segments). Used for MIDI save. */
    public Map<Integer, List<LyricSegment>> getLyricsByTrack() { return lyricsByTrack; }

    /**
     * Returns the lyric text at {@code col} for {@code track}, or null if none.
     */
    public String getLyric(int col, int track) {
        LyricSegment seg = findSegment(col, track);
        return seg != null ? seg.text : null;
    }

    /**
     * Adds or replaces the lyric at {@code col} for {@code track}.
     * The row (0=top, 1=mid, 2=bottom) is assigned automatically to avoid
     * overlapping with other segments on the same row: tries 0→1→2;
     * if all are occupied the text goes to row 0 (tough luck).
     */
    public void setLyric(int col, int track, String text) {
        List<LyricSegment> segs =
                lyricsByTrack.computeIfAbsent(track, k -> new ArrayList<>());
        // Remove any existing segment at this col
        segs.removeIf(s -> s.col == col);
        int w   = computeWidthCols(text);
        int row = assignRow(col, w, segs);
        segs.add(new LyricSegment(col, track, text, row, w));
        needsDrawing = true;
    }

    /**
     * Removes the lyric at {@code col} for {@code track} (no-op if absent).
     */
    public void removeLyric(int col, int track) {
        List<LyricSegment> segs = lyricsByTrack.get(track);
        if (segs != null) {
            segs.removeIf(s -> s.col == col);
            needsDrawing = true;
        }
    }

    /**
     * Esborra totes les lletres i surt del mode edició. S'ha de cridar quan
     * s'obre o es crea una partitura nova.
     */
    public void clear() {
        if (editMode) {
            editMode = false;
            editBuffer.setLength(0);
            editCursorCharPos = 0;
        }
        lyricsByTrack.clear();
        displayTrackId = 0;
        estrofa = 1;
        voltaQueSona = 0;
        if (offscreenGraphics != null) { needsDrawing = true; drawFullLyricsInOffscreen(); }
    }

    /**
     * Si el track actiu (displayTrackId) no té lletres carregades, canvia
     * automàticament al primer track que en té. S'ha de cridar just després
     * de carregar un fitxer (loadScore) per sincronitzar la vista.
     */
    public void syncDisplayTrackId() {
        boolean currentHasLyrics = nombreEstrofes(displayTrackId) > 0;
        if (!currentHasLyrics) {
            lyricsByTrack.entrySet().stream()
                    .filter(e -> !e.getValue().isEmpty())
                    .map(Map.Entry::getKey)
                    .findFirst()
                    .ifPresent(t -> displayTrackId = pistaDe(t));
        }
    }

    /**
     * Updates the track whose lyrics are drawn. Triggers a redraw of the
     * offscreen buffer so the new track's lyrics appear immediately.
     *
     * @param trackId  new display track ID
     */
    public void setDisplayTrackId(int trackId) {
        if (this.displayTrackId != trackId) {
            this.displayTrackId = trackId;
            if (offscreenGraphics != null) {
                needsDrawing = true;
                drawFullLyricsInOffscreen();
            }
        }
    }

    /** Pista de la qual s'estan dibuixant les lletres. */
    public int getDisplayTrackId() { return displayTrackId; }

    /** [CA] Pista i estrofa que es veuen, en una sola clau. / [EN] Track and verse on display, as one key. */
    public int getDisplayKey() { return clauVista(); }

    // -------------------------------------------------------------------------
    // Selecció de la franja (Ctrl + arrossegar)
    // -------------------------------------------------------------------------

    /**
     * [CA] Selecció viva a la franja: rang de columnes d'una pista. És estat de
     * la <b>interfície</b>, no de la partitura: no es desa al fitxer i no es
     * dibuixa al buffer offscreen —que és el que copien el PDF i l'SVG— sinó a
     * {@link #draw}, en coordenades de pantalla.
     * <p>
     * [EN] Live selection in the strip: a column range of one track. It is
     * <b>interface</b> state, not score state: it is never saved and never
     * drawn into the offscreen buffer —the one the PDF and SVG copy— but in
     * {@link #draw}, in screen coordinates.
     */
    private boolean selActive = false;
    private int     selTrack  = -1;
    private int     selColA   = -1;
    private int     selColB   = -1;

    /** Marca la selecció entre dues columnes (en qualsevol ordre) d'una pista. */
    public void setSelection(int track, int colA, int colB) {
        selActive = true;
        selTrack  = track;
        selColA   = colA;
        selColB   = colB;
    }

    /** Mou l'extrem mòbil de la selecció (l'arrossegada). */
    public void extendSelection(int col) {
        if (selActive) selColB = col;
    }

    /** Treu la selecció. No toca el text. */
    public void clearSelection() {
        selActive = false;
        selTrack  = -1;
        selColA   = -1;
        selColB   = -1;
    }

    public boolean isSelectionActive() { return selActive; }
    public int getSelTrack()    { return selTrack; }
    public int getSelFirstCol() { return Math.min(selColA, selColB); }
    public int getSelLastCol()  { return Math.max(selColA, selColB); }

    /**
     * [CA] Segments d'una pista amb la columna dins del rang, ordenats per
     * columna. La llista és nova; els segments, no: no se'ls ha de tocar el
     * text.
     * <p>
     * [EN] Segments of a track whose column falls in the range, ordered by
     * column. The list is new; the segments are not, so their text must not be
     * modified.
     */
    public List<LyricSegment> getSegmentsInRange(int track, int c1, int c2) {
        List<LyricSegment> out = new ArrayList<>();
        List<LyricSegment> segs = lyricsByTrack.get(track);
        if (segs == null) return out;
        for (LyricSegment seg : segs) {
            if (seg.col >= c1 && seg.col <= c2) out.add(seg);
        }
        out.sort((a, b) -> Integer.compare(a.col, b.col));
        return out;
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    /**
     * Returns the first segment whose {@code col} equals {@code col} for
     * {@code track}, or null.
     */
    private LyricSegment findSegment(int col, int track) {
        List<LyricSegment> segs = lyricsByTrack.get(track);
        if (segs == null) return null;
        for (LyricSegment s : segs) {
            if (s.col == col) return s;
        }
        return null;
    }

    /**
     * Returns the character index within {@code text} closest to
     * {@code offsetPx} pixels from the start of the text, measured with the
     * offscreen FontMetrics. Used to position the cursor on a mouse click.
     */
    private int charPositionFromPixel(String text, int offsetPx) {
        if (offscreenGraphics == null || offsetPx <= 0) return 0;
        FontMetrics fm = offscreenGraphics.getFontMetrics();
        for (int i = 0; i < text.length(); i++) {
            int wBefore = fm.stringWidth(text.substring(0, i));
            int wAfter  = fm.stringWidth(text.substring(0, i + 1));
            if (offsetPx <= (wBefore + wAfter) / 2) return i;
        }
        return text.length();
    }

    /**
     * Returns the segment for {@code track} that visually covers {@code col}:
     * exact start-column match first, then any segment whose span includes col.
     * Returns null if none.
     */
    private LyricSegment findSegmentAt(int col, int track) {
        LyricSegment exact = findSegment(col, track);
        if (exact != null) return exact;
        List<LyricSegment> segs = lyricsByTrack.getOrDefault(track, new ArrayList<>());
        for (LyricSegment s : segs) {
            if (col > s.col && col < s.col + s.widthCols) return s;
        }
        return null;
    }

    /**
     * Computes the width of {@code text} in score columns (ceiling), adding a
     * small padding. Falls back to 4 columns if the offscreen context is not
     * yet initialised.
     */
    private int computeWidthCols(String text) {
        if (offscreenGraphics == null) return 4;
        FontMetrics fm = offscreenGraphics.getFontMetrics();
        int px = fm.stringWidth(text) + 4; // 4 px right-padding
        return Math.max(1, (int) Math.ceil(px / Settings.getColWidth()));
    }

    /**
     * Assigns a row to a new segment at {@code col} with width {@code widthCols}
     * given the existing segments {@code segs} for the same track.
     * Priority: 0 (top) → 1 (middle) → 2 (bottom) → 0 (mala sort).
     */
    private int assignRow(int col, int widthCols, List<LyricSegment> segs) {
        for (int tryRow : new int[]{0, 1, 2}) {
            boolean overlap = false;
            for (LyricSegment s : segs) {
                if (s.row == tryRow && overlaps(col, widthCols, s.col, s.widthCols)) {
                    overlap = true;
                    break;
                }
            }
            if (!overlap) return tryRow;
        }
        return 0; // mala sort: all rows occupied
    }

    /** True if column range [colA, colA+wA) overlaps [colB, colB+wB). */
    private static boolean overlaps(int colA, int wA, int colB, int wB) {
        return colA < colB + wB && colB < colA + wA;
    }

    /**
     * Draws a single lyric segment into {@code g} using offscreen coordinates.
     * Each of the 3 lyrics rows occupies {@code rowHeight} pixels;
     * the text is vertically centred within its row.
     */
    private void drawSegment(LyricSegment seg, Graphics2D g) {
        FontMetrics fm = g.getFontMetrics();
        double rowH = Settings.getRowHeight();
        int x     = (int) Math.round(seg.col * Settings.getColWidth()) + 2;
        int textY = (int) (seg.row * rowH + (rowH + fm.getAscent() - fm.getDescent()) / 2.0);
        DrawKit.sillaba(g, seg.text, x, textY);
    }

    // -------------------------------------------------------------------------
    // Inline edit mode
    // -------------------------------------------------------------------------

    /** Returns true while the lyrics strip is in inline edit mode. */
    public boolean isEditMode() { return editMode; }

    public boolean isNeedsDrawing() { return needsDrawing; }
    public void setNeedsDrawing(boolean needsDrawing) { this.needsDrawing = needsDrawing; }

    /**
     * Enters inline edit mode at {@code col} for {@code track}.
     * If a committed segment already exists at that position its text is loaded
     * into the edit buffer and the segment is temporarily removed from the
     * committed store (it will be re-added on commit).
     * <p>
     * [CA] Una síl·laba <b>òrfena</b> (sense cap de nota sota seu, per exemple
     * d'un fitxer anterior a la vinculació lletra-nota) es troba directament pel
     * clic i no pel snap a la nota: així es pot editar o esborrar.
     * <p>
     * [EN] An <b>orphaned</b> syllable (with no note head under it, for
     * instance from a file older than the lyric-note link) is found directly by
     * the click and not by snapping to a note, so it can be edited or deleted.
     */
    public void startEdit(int col, int pista, double clickScreenX) {
        int track = clau(pista, getEstrofa());
        // Snap to the nearest note start at or before the clicked column.
        // Si no n'hi ha cap cap enrere (anacrusis buida), prova cap endavant.
        int noteCol = findNoteAtOrBefore(col, track);
        // Una síl·laba òrfena (sense cap de nota a sota, p. ex. d'un fitxer
        // antic) no es trobaria mai buscant la nota: es va a buscar directament,
        // perquè es pugui editar o esborrar.
        LyricSegment orphan = findSegmentAt(col, track);
        if (orphan != null && !hasNoteHeadAt(orphan.col, track)) {
            noteCol = orphan.col;
        }
        if (noteCol < 0) {
            noteCol = findNextCol(col - 1);  // col-1 perquè findNextCol comença a fromCol+1
            if (noteCol >= score.getNumCols()) noteCol = -1;
        }
        if (noteCol < 0) {
            MyDialogs.mostraMissatge(
                    I18n.t("myLyrics.noNotesBefore.warning"),
                    I18n.t("myLyrics.label"));
            return;
        }
        editMode       = true;
        editCursorCol  = noteCol;
        editTrack      = track;
        displayTrackId = pista;
        editBuffer.setLength(0);
        // If a committed segment exists at the snapped column, load it for editing.
        LyricSegment existing = findSegmentAt(noteCol, track);
        if (existing != null) {
            editCursorCol  = existing.col;
            editTrack      = existing.track;
            editLoadedExisting = true;
            editBuffer.append(existing.text);
            List<LyricSegment> segs = lyricsByTrack.get(existing.track);
            if (segs != null) segs.remove(existing);
            int textStartX = colToScreenX(existing.col) + 2;
            editCursorCharPos = charPositionFromPixel(
                    existing.text, (int)(clickScreenX - textStartX));
        } else {
            editCursorCharPos = 0;
        }
        updatePreviewRow();
        if (offscreenGraphics != null) { needsDrawing = true; drawFullLyricsInOffscreen(); }
    }

    /**
     * [CA] Passa pàgina si el cursor d'edició ha sortit de la pàgina visible,
     * perquè es pugui continuar escrivint la lletra sense haver de navegar a mà.
     * <p>
     * [EN] Turns the page if the editing cursor has moved outside the visible
     * page, so lyrics can be typed on without navigating by hand.
     */
    private void ensureEditCursorVisible() {
        if (!editMode) return;
        controller.ensureScoreColVisible(editCursorCol);
    }

    /**
     * Commits any pending text and exits edit mode.
     * Called on Enter, Escape, or when the user clicks outside the strip.
     */
    public void exitEditMode() {
        commitCurrentWord();
        editMode = false;
        if (offscreenGraphics != null) { needsDrawing = true; drawFullLyricsInOffscreen(); }
    }

    /**
     * Handles key-pressed events (special keys) while in edit mode: Enter and
     * Escape commit and leave, the arrows move the cursor, Backspace deletes
     * (and goes back to the previous segment when the buffer is empty), Space
     * advances to the next note and Shift+Space goes back to the previous one.
     * Any cursor move turns the page automatically when the target note falls
     * outside the visible page ({@link #ensureEditCursorVisible()}).
     *
     * @return true if the event was consumed (edit mode was active)
     */
    public boolean handleKeyPressed(KeyEvent e) {
        if (!editMode) return false;
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ENTER || code == KeyEvent.VK_ESCAPE) {
            exitEditMode();
        } else if (code == KeyEvent.VK_LEFT) {
            if (editCursorCharPos > 0) {
                editCursorCharPos--;
                needsDrawing = true; drawFullLyricsInOffscreen();
            }
        } else if (code == KeyEvent.VK_RIGHT) {
            if (editCursorCharPos < editBuffer.length()) {
                editCursorCharPos++;
                needsDrawing = true; drawFullLyricsInOffscreen();
            }
        } else if (code == KeyEvent.VK_BACK_SPACE) {
            if (editCursorCharPos > 0) {
                // Esborra el caràcter immediatament a l'esquerra del cursor
                editBuffer.deleteCharAt(editCursorCharPos - 1);
                editCursorCharPos--;
                updatePreviewRow();
                needsDrawing = true; drawFullLyricsInOffscreen();
            } else if (editBuffer.length() == 0) {
                // Buffer buit: torna al segment anterior i carrega'l per editar
                List<LyricSegment> segs = lyricsByTrack.get(editTrack);
                if (segs != null && !segs.isEmpty()) {
                    LyricSegment prev = null;
                    for (LyricSegment s : segs) {
                        if (s.col < editCursorCol) {
                            if (prev == null || s.col > prev.col) prev = s;
                        }
                    }
                    if (prev != null) {
                        editCursorCol     = prev.col;
                        editBuffer.setLength(0);
                        editLoadedExisting = true;
                        editBuffer.append(prev.text);
                        editCursorCharPos = editBuffer.length(); // cursor al final
                        segs.remove(prev);
                        updatePreviewRow();
                        needsDrawing = true; drawFullLyricsInOffscreen();
                        ensureEditCursorVisible();
                    }
                }
            }
        } else if (code == KeyEvent.VK_SPACE && e.isShiftDown()) {
            // Shift+Espai: commit i salta a la nota ANTERIOR (com findPrevCol)
            commitCurrentWord();
            int prevCol = findPrevCol(editCursorCol);
            editCursorCol = prevCol;
            // Carrega text existent a la nova posició, si n'hi ha
            LyricSegment existing = findSegmentAt(prevCol, editTrack);
            if (existing != null) {
                editLoadedExisting = true;
                editBuffer.append(existing.text);
                List<LyricSegment> segs = lyricsByTrack.get(editTrack);
                if (segs != null) segs.remove(existing);
            }
            editCursorCharPos = 0;  // cursor al principi
            updatePreviewRow();
            needsDrawing = true; drawFullLyricsInOffscreen();
            ensureEditCursorVisible();
        } else if (code == KeyEvent.VK_SPACE) {
            commitCurrentWord();  // reseteja editBuffer i editCursorCharPos
            // Advance to next note column (or next beat if no note found)
            editCursorCol = findNextCol(editCursorCol);
            // Load existing text at new position, if any
            LyricSegment existing = findSegment(editCursorCol, editTrack);
            if (existing != null) {
                editBuffer.append(existing.text);
                List<LyricSegment> segs = lyricsByTrack.get(editTrack);
                if (segs != null) segs.remove(existing);
                editLoadedExisting = true;
            }
            editCursorCharPos = 0;  // cursor al principi del segment (nou o existent)
            updatePreviewRow();
            needsDrawing = true; drawFullLyricsInOffscreen();
            ensureEditCursorVisible();
        }
        return true; // consume all key events while in edit mode
    }

    /**
     * Handles key-typed events (printable characters) while in edit mode.
     *
     * @return true if the event was consumed (edit mode was active)
     */
    public boolean handleKeyTyped(KeyEvent e) {
        if (!editMode) return false;
        char c = e.getKeyChar();
        // Ignore control characters and chars handled by keyPressed
        if (c == KeyEvent.CHAR_UNDEFINED || c < 32 || c == 127
                || c == ' ' || c == '\n' || c == '\r') {
            return true;
        }
        // Hyphen: insert at cursor, commit and advance to next note (like space)
        if (c == '-') {
            editBuffer.insert(editCursorCharPos, '-');
            editCursorCharPos++;
            commitCurrentWord();  // reseteja editBuffer i editCursorCharPos
            editCursorCol = findNextCol(editCursorCol);
            // Load existing text at new position, if any
            LyricSegment existing = findSegment(editCursorCol, editTrack);
            if (existing != null) {
                editBuffer.append(existing.text);
                List<LyricSegment> segs = lyricsByTrack.get(editTrack);
                if (segs != null) segs.remove(existing);
                editLoadedExisting = true;
            }
            editCursorCharPos = 0;  // cursor al principi del segment nou
            updatePreviewRow();
            needsDrawing = true; drawFullLyricsInOffscreen();
            ensureEditCursorVisible();
            return true;
        }
        // Normal character: insert at cursor position and advance
        editBuffer.insert(editCursorCharPos, c);
        editCursorCharPos++;
        updatePreviewRow();
        needsDrawing = true; drawFullLyricsInOffscreen();
        return true;
    }

    // ---- private helpers for edit mode ----

    /**
     * [CA] Confirma el buffer d'edició com a segment real (si no és buit) i
     * marca la partitura com a modificada. També la marca quan el buffer queda
     * buit però s'havia carregat un segment existent: esborrar text del tot
     * també és un canvi que s'ha de desar. La marca es fa aquí i no a
     * {@code setLyric}, que també l'usen la càrrega MIDI, l'undo i l'enganxa.
     * <p>
     * [EN] Commits the edit buffer as a real segment (if non-empty) and marks
     * the score as modified. It also marks it when the buffer ends up empty but
     * an existing segment had been loaded: deleting text entirely is a change
     * that must be saved too. The flag is set here and not in {@code setLyric},
     * which is also used by MIDI loading, undo and paste.
     */
    private void commitCurrentWord() {
        String text = editBuffer.toString().trim();
        if (!text.isEmpty()) {
            setLyric(editCursorCol, editTrack, text);
            controller.setNeedsSaving(true);
        } else if (editLoadedExisting) {
            // Hi havia text i s'ha esborrat del tot: també és un canvi.
            controller.setNeedsSaving(true);
        }
        // setLyric no marca res per si sol: també l'usen la càrrega MIDI i
        // l'undo, i marcar-hi deixaria una partitura acabada de carregar com a
        // modificada. Per això la marca es fa aquí, que només s'arriba editant.
        editLoadedExisting = false;
        editBuffer.setLength(0);
        editCursorCharPos = 0;
    }

    /**
     * Recalculates {@link #previewRow} based on the current edit buffer width
     * and the committed segments of the current track. When the buffer is empty
     * a width of 1 column is used so the cursor already points to the row where
     * the next text will appear.
     */
    private void updatePreviewRow() {
        int w = (editBuffer.length() == 0)
                ? 1
                : computeWidthCols(editBuffer.toString());
        List<LyricSegment> segs = lyricsByTrack.getOrDefault(editTrack, new ArrayList<>());
        previewRow = assignRow(editCursorCol, w, segs);
    }

    /**
     * Returns the first score column after {@code fromCol} that contains at
     * least one note belonging to {@code editTrack}. Falls back to the next
     * beat boundary if no such column is found before the end of the score.
     */
    /**
     * Returns the score column of the nearest note start (visible, not linked)
     * belonging to {@code track} at or before {@code col}, or -1 if none exists.
     */
    /**
     * [CA] Cert si la pista té el cap d'alguna nota visible a la columna (a
     * qualsevol altura). És el que dóna sentit a una síl·laba: la lletra
     * penja del cap de la nota, i si ja no n'hi ha cap queda òrfena.
     * <p>
     * [EN] True if the track has the head of some visible note at the column
     * (at any pitch). That is what gives a syllable its meaning: the lyric
     * hangs from the note head, and with none left it is orphaned.
     *
     * @param col   [CA] columna / [EN] column
     * @param track [CA] id de la pista / [EN] track id
     * @return [CA] cert si hi ha cap de nota / [EN] true if a note head exists
     */
    public boolean hasNoteHeadAt(int col, int clau) {
        int track = pistaDe(clau);
        int nKeys = score.getnKeys();
        for (int key = 0; key < nKeys; key++) {
            MyGridSquare sq = score.getGridSquare(key, col);
            if (sq == null) continue;
            for (MyGridSquare.SubSquare note : sq.getPoliNotes()) {
                if (note.getTrack() == track && note.isVisible() && !note.isLinked()) {
                    return true;
                }
            }
        }
        return false;
    }

    private int findNoteAtOrBefore(int col, int clau) {
        int track = pistaDe(clau);
        int nKeys = score.getnKeys();
        for (int c = col; c >= 0; c--) {
            for (int key = 0; key < nKeys; key++) {
                MyGridSquare sq = score.getGridSquare(key, c);
                if (sq != null) {
                    for (MyGridSquare.SubSquare note : sq.getPoliNotes()) {
                        if (note.getTrack() == track
                                && note.isVisible()
                                && !note.isLinked()) {
                            return c;
                        }
                    }
                }
            }
        }
        return -1;
    }

    private int findNextCol(int fromCol) {
        int nKeys = score.getnKeys();
        int nCols = score.getNumCols();
        for (int col = fromCol + 1; col < nCols; col++) {
            for (int key = 0; key < nKeys; key++) {
                MyGridSquare sq = score.getGridSquare(key, col);
                if (sq != null) {
                    for (MyGridSquare.SubSquare note : sq.getPoliNotes()) {
                        // Inici de nota: visible i no linked (no és una prolongació)
                        if (note.getTrack() == pistaDe(editTrack)
                                && note.isVisible()
                                && !note.isLinked()) {
                            return col;
                        }
                    }
                }
            }
        }
        // Fallback: advance by one beat
        return fromCol + Settings.getnColsBeat();
    }

    /**
     * Returns the first score column strictly before {@code fromCol} that
     * contains at least one note start (visible and not linked) belonging to
     * {@code editTrack}. Falls back to the previous beat boundary if none found.
     */
    private int findPrevCol(int fromCol) {
        int nKeys = score.getnKeys();
        for (int col = fromCol - 1; col >= 0; col--) {
            for (int key = 0; key < nKeys; key++) {
                MyGridSquare sq = score.getGridSquare(key, col);
                if (sq != null) {
                    for (MyGridSquare.SubSquare note : sq.getPoliNotes()) {
                        if (note.getTrack() == pistaDe(editTrack)
                                && note.isVisible()
                                && !note.isLinked()) {
                            return col;
                        }
                    }
                }
            }
        }
        // Fallback: go back one beat (clamp to 0)
        return Math.max(0, fromCol - Settings.getnColsBeat());
    }

    /**
     * [CA] Factor d'escala horitzontal de la franja quan la compressió
     * fit-anacrusi és activa a la primera pàgina: la vista hi mostra un compàs
     * de més, i les columnes es dibuixen més estretes en la mateixa amplada.
     * Retorna 1.0 quan no s'aplica.
     * <p>
     * [EN] Horizontal scale factor of the strip when fit-anacrusis compression
     * is active on the first page: the view shows one extra measure there, so
     * columns are drawn narrower within the same width. Returns 1.0 otherwise.
     *
     * @return [CA] factor d'escala (1.0 = sense compressió) / [EN] scale factor (1.0 = no compression)
     */
    private double getFitScaleX() {
        return controller.getCam().getViewWindow().scale;
    }

    /**
     * Converts a score column index to a screen X coordinate, taking the
     * current camera scroll position into account. It uses the camera's
     * {@link MyCamera.ViewWindow}, so during playback it follows the smooth
     * fractional scroll exactly like the grid and the chord strip.
     *
     * @param col  score column
     * @return screen X in panel coordinates
     */
    private int colToScreenX(int col) {
        return (int) Math.round(controller.getCam().getViewWindow().colToScreenX(col));
    }

    // -------------------------------------------------------------------------
    // Offscreen buffer
    // -------------------------------------------------------------------------

    /**
     * Allocates the offscreen BufferedImage and draws the full lyrics content
     * into it. Call this whenever the score layout changes (mirrors
     * MyChordSymbolLine.initOffscreen()).
     */
    public java.awt.image.BufferedImage getOffscreenImage() {
        return offscreenImage;
    }

    public void initOffscreen() {
        if (offscreenGraphics != null) {
            offscreenGraphics.dispose();
        }
        int w = (int) (score.getNColsBuffer() * Settings.getColWidth());
        int h = (int) (nRows * Settings.getRowHeight());
        offscreenImage = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        offscreenGraphics = offscreenImage.createGraphics();
        DrawKit.preparaOffscreen(offscreenGraphics);
        // Font explícita proporcional a l'alçada de fila per garantir llegibilitat.
        int fontSize = Math.max(12, (int) Math.round(Settings.getRowHeight() * 0.85));
        DrawKit.fontDeLletra(offscreenGraphics, fontSize);
        Utilities.printOutWithPriority(false,
                "MyLyrics::initOffscreen: w=" + w + ", h=" + h + ", fontSize=" + fontSize);
        needsDrawing = true;
        drawFullLyricsInOffscreen();
    }

    public void resizeOffscreen(int newNCols) {
        if (offscreenImage == null) { initOffscreen(); return; }
        int newW = (int) (newNCols * Settings.getColWidth());
        int oldW = offscreenImage.getWidth();
        if (newW <= oldW) return;
        int h = offscreenImage.getHeight();
        BufferedImage newImg = new BufferedImage(newW, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D newG = newImg.createGraphics();
        DrawKit.ampliaOffscreen(newG, offscreenImage, oldW, newW, h);
        offscreenGraphics.dispose();
        offscreenImage = newImg;
        offscreenGraphics = newG;
    }

    /**
     * Draws the full lyrics content into the offscreen buffer using absolute
     * pixel coordinates (col * colWidth, 0). Call this whenever lyric data
     * changes.
     */
    public void drawFullLyricsInOffscreen() {
        synchronized (offscreenGraphics) {
            if (!needsDrawing) return;
            // Clear background
            DrawKit.fons(offscreenGraphics, 0, 0,
                    offscreenImage.getWidth(), offscreenImage.getHeight());

            int numCols = score.getNumCols();

            // Committed lyrics for the current display track. Sempre es dibuixen
            // al buffer offscreen (a escala 1:1, sense comprimir), perquè és
            // l'única font que fan servir l'exportació SVG i el PDF (no criden
            // draw()). Quan el fit comprimeix la vista en pantalla, draw() torna
            // a dibuixar aquest mateix text en screen-space per evitar que es
            // vegi borrós, i evita blitejar aquest buffer per no duplicar-lo.
            List<LyricSegment> segs = visibles(true);
            // Només al PDF: la lletra més gran (la imatge es redueix en incrustar-la).
            java.awt.Font fontAbans = offscreenGraphics.getFont();
            if (DrawKit.isModePdf() && DrawKit.proporcioDeLletraPdf() != 1.0) {
                offscreenGraphics.setFont(fontAbans.deriveFont(
                        (float) (fontAbans.getSize2D() * DrawKit.proporcioDeLletraPdf())));
            }
            DrawKit.comencaLletra(offscreenGraphics, false);
            for (LyricSegment seg : segs) drawSegment(seg, offscreenGraphics);
            // El que es canta igual a cada volta, més fluix: es veu, però és d'una altra estrofa.
            DrawKit.comencaLletra(offscreenGraphics, true);
            for (LyricSegment seg : visibles(false)) drawSegment(seg, offscreenGraphics);
            offscreenGraphics.setFont(fontAbans);

            // Preview: text currently being typed (shown in dark-grey).
            if (editMode && editBuffer.length() > 0 && editTrack == clauVista()) {
                DrawKit.comencaLletra(offscreenGraphics, true);
                LyricSegment preview = new LyricSegment(
                        editCursorCol, editTrack,
                        editBuffer.toString(), previewRow, 0);
                drawSegment(preview, offscreenGraphics);
            }
            needsDrawing = false;
        }
    }



    // -------------------------------------------------------------------------
    // draw
    // -------------------------------------------------------------------------

    /**
     * Extracts the visible slice from the offscreen buffer and blits it to
     * the screen (mirrors MyChordSymbolLine.draw()).
     *
     * @param g [CA] context gràfic on dibuixar / [EN] graphics context to draw on
     */
    @Override
    public void draw(Graphics2D g) {
        if (Settings.SHOW_DRAW_HIERARCHY) {
            Utilities.printOutWithPriority(5,
                    "MyLyrics::draw: drawing " + this.getClass());
        }
        if (offscreenImage != null) {
            if (needsDrawing) drawFullLyricsInOffscreen();
            // La finestra la decideix la càmera (vegeu MyCamera.ViewWindow): la
            // lletra llisca amb la graella i els acords, a velocitat constant.
            MyCamera.ViewWindow view = controller.getCam().getViewWindow();
            int x1 = view.camX;
            int y1 = (int) Math.round(screenPosY);
            int w  = view.camW;
            int h  = (int) Math.ceil(height);

            // Quan el fit comprimeix la vista, el buffer offscreen (sempre ple, a
            // escala 1:1, per a l'exportació SVG/PDF) es veuria borrós si es
            // blitegés comprimit; s'omet el blit i es dibuixa el text nítid en
            // screen-space més avall, que ja cobreix tota la zona visible.
            double fitScaleXScreen = view.scale;
            if (fitScaleXScreen >= 1.0) {
                view.blit(g, offscreenImage, y1, h);
            }

            // Text en screen-space quan fit actiu: evita text borrós per la compressió offscreen.
            if (fitScaleXScreen < 1.0) {
                java.awt.Font prevFont = g.getFont();
                Color prevColor = g.getColor();
                Shape prevClip = DrawKit.retalla(g, x1, y1, w, h);
                DrawKit.preparaTextComprimit(g);
                DrawKit.restauraFont(g, offscreenGraphics.getFont());
                FontMetrics fmScreen = g.getFontMetrics();
                double rowH = Settings.getRowHeight();
                // Segments confirmats
                for (boolean propies : new boolean[]{true, false}) {
                    DrawKit.comencaLletra(g, !propies);
                    for (LyricSegment seg : visibles(propies)) {
                        int segX = colToScreenX(seg.col) + 2;
                        int segY = (int) Math.round(screenPosY + seg.row * rowH
                                + (rowH + fmScreen.getAscent() - fmScreen.getDescent()) / 2.0);
                        DrawKit.sillabaEscalada(g, seg.text, segX, segY, fitScaleXScreen);
                    }
                }
                // Preview (text en curs d'edició)
                if (editMode && editBuffer.length() > 0 && editTrack == clauVista()) {
                    DrawKit.comencaLletra(g, true);
                    int previewX = colToScreenX(editCursorCol) + 2;
                    int textY = (int) Math.round(screenPosY + previewRow * rowH
                            + (rowH + fmScreen.getAscent() - fmScreen.getDescent()) / 2.0);
                    DrawKit.sillabaEscalada(g, editBuffer.toString(), previewX, textY, fitScaleXScreen);
                }
                DrawKit.restauraFont(g, prevFont);
                DrawKit.restauraTinta(g, prevColor);
                DrawKit.restauraRetall(g, prevClip);
            }

            // Línies de beat i compàs en screen-space per evitar que desapareguin
            // quan l'imatge s'escala amb fit-anacrusis.
            {
                int numCols = Math.min(score.getNumCols(), view.fiVisible());
                boolean[] isBeat    = new boolean[numCols + 1];
                boolean[] isMeasure = new boolean[numCols + 1];
                score.computeBeatMeasureLines(numCols + 1, isBeat, isMeasure);
                view.drawBeatAndMeasureLines(g, isBeat, isMeasure, y1, y1 + h, y1, h);
            }

            // Doble barra al stopCol — sempre actualitzada en coordenades de pantalla
            int stopC = controller.getAllPurposeScore().getStopCol();
            if (stopC > 0 && controller.getAllPurposeScore().isStopMarkerValid()) {
                view.drawStopBar(g, stopC, y1, y1 + h, y1, h);
            }
        }

        // Selecció: franja translúcida per sobre del text ja dibuixat. Va aquí i
        // no al buffer offscreen perquè el PDF i l'SVG copien aquell buffer i la
        // selecció no s'ha d'imprimir.
        if (selActive && selTrack == clauVista()) {
            int sx1 = colToScreenX(getSelFirstCol());
            int sx2 = colToScreenX(getSelLastCol() + 1);
            if (sx2 > sx1) {
                Shape oldClip = DrawKit.retalla(g, (int) screenPosX, (int) screenPosY, (int) width, (int) height);
                DrawKit.seleccioLletra(g, sx1, (int) screenPosY, sx2 - sx1, (int) height);
                DrawKit.restauraRetall(g, oldClip);
            }
        }

        // Border drawn after the image blit so the top separator line
        // (between the score and the lyrics) is not overwritten by the
        // white offscreen background.
        DrawKit.voraDeComponent(g, (int) screenPosX, (int) screenPosY, (int) width, (int) height);

        // Cursor: vertical bar after the last typed character (screen coords)
        if (editMode) {
            double rowH = Settings.getRowHeight();
            // Text in drawSegment starts at col*colWidth+2 (offscreen), which maps
            // to colToScreenX(col)+2 on screen.  Add the pixel width of typed text
            // so the cursor sits right after the last character (normal text cursor).
            // Use the offscreen FontMetrics so the measurement matches the rendered text.
            FontMetrics fm = offscreenGraphics != null
                    ? offscreenGraphics.getFontMetrics()
                    : g.getFontMetrics();
            // Only measure the text to the LEFT of the cursor (not the full buffer)
            int safePos = Math.min(editCursorCharPos, editBuffer.length());
            int typedPxRaw = fm.stringWidth(editBuffer.substring(0, safePos));
            // Aplica la mateixa scaleX que colToScreenX perquè el cursor coincideixi
            // amb el text comprimit pel fit (sense comprimir quedaria fora del text).
            double fitScaleX = getFitScaleX();
            int typedPx = (int) Math.round(typedPxRaw * fitScaleX);
            int cursorX  = colToScreenX(editCursorCol) + 2 + typedPx;
            int cursorY1 = (int) Math.round(screenPosY + previewRow * rowH) + 2;
            int cursorY2 = (int) Math.round(screenPosY + (previewRow + 1) * rowH) - 2;
            DrawKit.cursorDeText(g, cursorX, cursorY1, cursorY2);
        }
    }

    /**
     * Shifts lyric segments at or after fromCol by delta columns.
     * If delta is negative (delete), segments exactly at fromCol are discarded.
     * Creates new LyricSegment objects since col is final.
     */
    /** [CA] Treu les síl·labes de {@code n} columnes i corre les de després. / [EN] Removes n columns. */
    public void deleteSegments(int col, int n) {
        for (List<LyricSegment> segs : lyricsByTrack.values()) {
            segs.removeIf(s -> s.col >= col && s.col < col + n);
            segs.replaceAll(s -> s.col < col ? s : new LyricSegment(s.col - n, s.track, s.text, s.row, s.widthCols));
        }
    }

    /** [CA] Una còpia de tota la lletra. / [EN] A copy of all the lyrics. */
    public Map<Integer, List<LyricSegment>> copiaDeTot() {
        Map<Integer, List<LyricSegment>> r = new java.util.HashMap<>();
        for (Map.Entry<Integer, List<LyricSegment>> e : lyricsByTrack.entrySet()) r.put(e.getKey(), new ArrayList<>(e.getValue()));
        return r;
    }

    /** [CA] Posa la lletra desada amb {@link #copiaDeTot}. / [EN] Restores a saved copy. */
    public void posaTot(Map<Integer, List<LyricSegment>> tot) {
        lyricsByTrack.clear();
        for (Map.Entry<Integer, List<LyricSegment>> e : tot.entrySet()) lyricsByTrack.put(e.getKey(), new ArrayList<>(e.getValue()));
    }

    public void shiftSegmentsFrom(int fromCol, int delta) {
        for (List<LyricSegment> segments : lyricsByTrack.values()) {
            List<LyricSegment> updated = new ArrayList<>();
            for (LyricSegment seg : segments) {
                if (delta < 0 && seg.col == fromCol) continue; // deleted column
                if (seg.col >= fromCol) {
                    updated.add(new LyricSegment(seg.col + delta, seg.track, seg.text, seg.row, seg.widthCols));
                } else {
                    updated.add(seg);
                }
            }
            segments.clear();
            segments.addAll(updated);
        }
    }

    // =========================================================================
    // Inner class: LyricSegment
    // =========================================================================

    /**
     * A single lyric text fragment attached to a specific score column and
     * MIDI track. The {@code row} field (0=top, 1=middle, 2=bottom) is
     * assigned automatically to avoid visual overlap with neighbouring
     * segments on the same row.
     */
    public static class LyricSegment {

        /** Score column where the segment starts (exact column where the user clicked). */
        public final int col;
        /** MIDI track index this segment belongs to. */
        public final int track;
        /** The lyric text. */
        public String text;
        /**
         * Row within the lyrics strip: 0 = top, 1 = middle, 2 = bottom.
         * Assigned automatically by {@link MyLyrics#assignRow}.
         */
        public int row;
        /**
         * Width of this segment expressed in score columns (ceiling of
         * pixelWidth / colWidth). Used for overlap detection.
         */
        public int widthCols;

        public LyricSegment(int col, int track, String text, int row, int widthCols) {
            this.col       = col;
            this.track     = track;
            this.text      = text;
            this.row       = row;
            this.widthCols = widthCols;
        }
    }
}
