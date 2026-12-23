package dodecagraphone.model.mxl;

import dodecagraphone.model.ToneRange;
import dodecagraphone.model.chord.Chord;
import dodecagraphone.model.component.MyGridScore.ScoreChange;
import dodecagraphone.model.component.MyMidiScore;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;

/**
 * [CA] Una partitura en columnes, sense cap interfície: el pas intermedi entre el
 * MIDI propi i el MusicXML. {@link #deSequencia} la llegeix d'una seqüència com les
 * que desa l'aplicació i {@link #aSequencia} la torna a escriure, perquè obrir un
 * MXL passi pel mateix {@code readMidiScore} que un MIDI. La música hi és escrita amb
 * les marques de repetició, plegada; {@link #desplega} en fa una altra de seguida, tal
 * com sona. Les alçades són les que <b>sonen</b>.
 * <p>
 * [EN] A score in columns, with no UI: the step between the app's MIDI and
 * MusicXML. The music is folded, with its repeat marks; {@link #desplega} returns it
 * as played. Pitches are <b>sounding</b> pitches.
 */
public final class Partitura {

    public static final int ID_ACORDS = 1003;
    public static final int ID_BATERIA = 1005;

    /** [CA] Una nota: columna, durada en columnes, alçada que sona i volum. / [EN] A note. */
    public static final class Nota {
        public final int col, len, pitch, vel;
        public Nota(int col, int len, int pitch, int vel) {
            this.col = col; this.len = len; this.pitch = pitch; this.vel = vel;
        }
        public int fi() { return col + len; }
        @Override public String toString() { return col + "+" + len + ":" + pitch + "/" + vel; }
    }

    /** [CA] Una pista. / [EN] A track. */
    public static final class Pista {
        public int id;
        public String nom = "";
        public int programa = 0;
        public int canal = 0;
        /** [CA] Les metadades de la pista (visible, velocity…). / [EN] The track's own metadata. */
        public final Map<String, String> dades = new LinkedHashMap<>();
        public final List<Nota> notes = new ArrayList<>();
        /** [CA] La lletra: estrofa (des d'1) → columna → síl·laba. / [EN] Lyrics: verse → column → syllable. */
        public final TreeMap<Integer, TreeMap<Integer, String>> estrofes = new TreeMap<>();

        public TreeMap<Integer, String> lletra(int estrofa) {
            return estrofes.computeIfAbsent(estrofa, k -> new TreeMap<>());
        }

        public boolean esBateria() { return id == ID_BATERIA; }
        public boolean esAcords() { return id == ID_ACORDS; }
        public int volum() {
            try { return Integer.parseInt(dades.getOrDefault("velocity", "")); }
            catch (NumberFormatException e) { return -1; }
        }
    }

    /** [CA] Columnes per negra. / [EN] Columns per quarter. */
    public final int q;
    public String titol = "", autor = "";
    /** [CA] Textos de configuració de la capçalera (choice=, noteDisplayMode=…). / [EN] Header settings. */
    public final List<String> ajustos = new ArrayList<>();
    public final List<Pista> pistes = new ArrayList<>();
    /** [CA] Acords, com a {@code basicString()} o text lliure. / [EN] Chords. */
    public final TreeMap<Integer, String> acords = new TreeMap<>();
    /** [CA] Marques. La de la columna 0 porta sempre tempo, tonalitat i compàs. / [EN] Marks. */
    public final TreeMap<Integer, ScoreChange> canvis = new TreeMap<>();

    public Partitura(int q) { this.q = q; }

    private static final String[] AJUSTOS = {"description=", "choice=", "choiceExtended=",
        "usePentagramaStrips=", "noteDisplayMode=", "fitAnacrusis=", "useMobileDo=", "useScreenKeyboardRight="};

    public static boolean esAjust(String t) {
        for (String a : AJUSTOS) if (t.startsWith(a)) return true;
        return false;
    }

    // ── Consultes ───────────────────────────────────────────────────────────

    /** [CA] Fi de la música: notes, acords i lletra. / [EN] End of the music. */
    public int fiContingut() {
        int f = 0;
        for (Pista p : pistes) {
            for (Nota n : p.notes) f = Math.max(f, n.fi());
            for (TreeMap<Integer, String> l : p.estrofes.values()) if (!l.isEmpty()) f = Math.max(f, l.lastKey() + 1);
        }
        if (!acords.isEmpty()) f = Math.max(f, acords.lastKey() + 1);
        return f;
    }

    /** [CA] Primera columna amb música. / [EN] First column with music. */
    public int iniciContingut() {
        int f = Integer.MAX_VALUE;
        for (Pista p : pistes) {
            for (Nota n : p.notes) f = Math.min(f, n.col);
            for (TreeMap<Integer, String> l : p.estrofes.values()) if (!l.isEmpty()) f = Math.min(f, l.firstKey());
        }
        if (!acords.isEmpty()) f = Math.min(f, acords.firstKey());
        return f == Integer.MAX_VALUE ? 0 : f;
    }

    public ScoreChange vigent(int col) {
        ScoreChange r = new ScoreChange();
        for (ScoreChange c : canvis.headMap(col, true).values()) r.mergeFrom(c);
        r.repeats.clear();
        r.part = null;
        return r;
    }

    public ScoreChange canvi(int col) {
        return canvis.computeIfAbsent(col, k -> new ScoreChange());
    }

    /**
     * [CA] Barres de compàs fins a la primera que cau a {@code fi} o més enllà,
     * amb el mateix comptador que {@code MyGridScore.computeBeatMeasureLines}.
     * [EN] Barlines up to the first one at or after {@code fi}, with the same
     * counter as the grid.
     */
    public List<Integer> barres(int fi) {
        List<Integer> r = new ArrayList<>();
        ScoreChange b = vigent(0);
        int temps = b.nBeatsMeasure, colsTemps = MidiColumnes.colsTemps(q, b.beatFigure);
        int c = 0, t = 0;
        for (int col = 0; ; col++) {
            ScoreChange sc = canvis.get(col);
            if (sc != null) {
                if (sc.beatFigure != null) colsTemps = MidiColumnes.colsTemps(q, sc.beatFigure);
                if (sc.nBeatsMeasure != null) { temps = sc.nBeatsMeasure; c = 0; t = 0; }
                else if (sc.colInBeatPhase != null || sc.measurePhase != null) {
                    c = sc.colInBeatPhase != null ? sc.colInBeatPhase : 0;
                    t = sc.measurePhase != null ? sc.measurePhase : 0;
                }
            }
            if (c == 0 && t == 0) {
                r.add(col);
                if (col >= fi && col > 0) return r;
            }
            if (++c >= colsTemps) { c = 0; if (++t >= temps) t = 0; }
        }
    }

    // ── Repeticions ─────────────────────────────────────────────────────────

    /**
     * [CA] On comença de debò la música: el silenci que hi ha abans d'una anacrusa no
     * es repeteix ni s'escriu (el mateix criteri que fa servir la graella per comptar
     * des del compàs 0: ha d'omplir almenys un temps).
     * [EN] Where the music really starts: the rest before a pickup is neither repeated nor written.
     */
    public static int inici(int iniciContingut, int colsTemps, int colsCompas) {
        int ini = iniciContingut / colsTemps * colsTemps;
        return ini >= colsCompas ? 0 : ini;
    }

    /** [CA] Els compassos escrits, amb els signes de repetició. / [EN] The written measures. */
    public List<Compas> compassos() {
        ScoreChange c0 = vigent(0);
        int temps = MidiColumnes.colsTemps(q, c0.beatFigure);
        int fi = Math.max(1, fiContingut());
        for (Map.Entry<Integer, ScoreChange> e : canvis.entrySet()) if (!e.getValue().repeats.isEmpty()) fi = Math.max(fi, e.getKey());
        List<Integer> b = barres(fi);
        return Repeticions.compassos(canvis, b, inici(iniciContingut(), temps, temps * c0.nBeatsMeasure), b.get(b.size() - 1));
    }

    /**
     * [CA] La mateixa música escrita de seguida, tal com sona, sense marques de repetició.
     * Si no n'hi ha cap, torna la mateixa partitura.
     * [EN] The same music written out as played, with no repeat marks.
     */
    public Partitura desplega() {
        if (!Repeticions.nHiHa(canvis)) return this;
        List<Compas> w = compassos();
        List<Integer> ordre = Repeticions.ordre(w);
        int[] sec = Repeticions.seccions(w.size(), ordre);
        Partitura r = new Partitura(q);
        r.titol = titol;
        r.autor = autor;
        r.ajustos.addAll(ajustos);
        Map<String, TreeSet<Integer>> escrites = new HashMap<>();
        for (Pista p : pistes) {
            Pista n = new Pista();
            n.id = p.id; n.nom = p.nom; n.programa = p.programa; n.canal = p.canal;
            n.dades.putAll(p.dades);
            r.pistes.add(n);
            for (int i = 0; i < w.size(); i++)
                for (Map.Entry<Integer, TreeMap<Integer, String>> v : p.estrofes.entrySet())
                    if (!v.getValue().subMap(w.get(i).inici, true, w.get(i).fi(), false).isEmpty())
                        escrites.computeIfAbsent(p.id + "/" + sec[i], k -> new TreeSet<>()).add(v.getKey());
        }
        int ini = w.get(0).inici, c = ini;
        r.canvi(0).mergeFrom(vigent(0));
        for (Map.Entry<Integer, ScoreChange> e : canvis.subMap(0, false, ini, true).entrySet()) r.canvi(e.getKey()).mergeFrom(e.getValue());
        int[] vegada = new int[w.size()];
        for (int k = 0; k < ordre.size(); ) {
            // Un tros seguit: fins al proper salt
            int j = k;
            while (j + 1 < ordre.size() && ordre.get(j + 1) == ordre.get(j) + 1) j++;
            int s = w.get(ordre.get(k)).inici, e = w.get(ordre.get(j)).fi(), d = c - s;
            if (k > 0) {
                ScoreChange ara = r.vigent(c), cal = vigent(s), nou = r.canvi(c);
                if (!cal.tempo.equals(ara.tempo)) nou.tempo = cal.tempo;
                if (!cal.midiKey.equals(ara.midiKey) || !cal.scaleMode.equals(ara.scaleMode)) { nou.midiKey = cal.midiKey; nou.scaleMode = cal.scaleMode; }
                if (!cal.nBeatsMeasure.equals(ara.nBeatsMeasure) || !cal.beatFigure.equals(ara.beatFigure)) {
                    nou.nBeatsMeasure = cal.nBeatsMeasure;
                    nou.beatFigure = cal.beatFigure;
                    nou.nColsBeat = MidiColumnes.colsTemps(q, cal.beatFigure);
                }
                int[] fase = fase(s);
                nou.colInBeatPhase = fase[0];
                nou.measurePhase = fase[1];
                for (Pista p : pistes) {
                    Integer va = ara.trackVelocities.get(p.id), vc = cal.trackVelocities.get(p.id);
                    if (va != null && vc == null) vc = p.volum();
                    if (vc != null && !vc.equals(va)) nou.trackVelocities.put(p.id, vc);
                    Integer ia = ara.trackInstruments.get(p.id), ic = cal.trackInstruments.get(p.id);
                    if (ia != null && ic == null) ic = p.programa;
                    if (ic != null && !ic.equals(ia)) nou.trackInstruments.put(p.id, ic);
                }
            }
            for (Map.Entry<Integer, ScoreChange> x : canvis.subMap(s, false, e, false).entrySet()) r.canvi(x.getKey() + d).mergeFrom(x.getValue());
            String titolPart = k == 0 ? partInicial(s) : canvis.containsKey(s) ? canvis.get(s).part : null;
            if (titolPart != null) r.canvi(k == 0 ? 0 : c).part = titolPart;
            for (Map.Entry<Integer, String> x : acords.subMap(s, true, e, false).entrySet()) r.acords.put(x.getKey() + d, x.getValue());
            for (int t = 0; t < pistes.size(); t++) {
                Pista p = pistes.get(t), n = r.pistes.get(t);
                for (Nota x : p.notes)
                    if (x.col >= s && x.col < e) n.notes.add(new Nota(x.col + d, Math.min(x.len, e - x.col), x.pitch, x.vel));
            }
            for (; k <= j; k++) {
                int i = ordre.get(k);
                vegada[i]++;
                for (int t = 0; t < pistes.size(); t++) {
                    TreeSet<Integer> v = escrites.get(pistes.get(t).id + "/" + sec[i]);
                    if (v == null) continue;
                    for (Map.Entry<Integer, String> x : pistes.get(t).lletra(Repeticions.estrofa(vegada[i], v))
                            .subMap(w.get(i).inici, true, w.get(i).fi(), false).entrySet())
                        r.pistes.get(t).lletra(1).put(x.getKey() + d, x.getValue());
                }
            }
            c += e - s;
        }
        for (ScoreChange x : r.canvis.values()) x.repeats.clear();
        r.canvis.values().removeIf(ScoreChange::isEmpty);
        return r;
    }

    /** [CA] El títol de la primera part, que pot ser a la columna 0 encara que la música comenci
     *  després (anacrusi). / [EN] Title of the first section, at or before column {@code fins}. */
    String partInicial(int fins) {
        String r = null;
        for (ScoreChange c : canvis.headMap(fins, true).values()) if (c.part != null) r = c.part;
        return r;
    }

    /** [CA] Columna dins del temps i temps dins del compàs. / [EN] Column in the beat and beat in the measure. */
    private int[] fase(int fins) {
        ScoreChange b = vigent(0);
        int temps = b.nBeatsMeasure, colsTemps = MidiColumnes.colsTemps(q, b.beatFigure);
        int c = 0, t = 0;
        for (int col = 0; ; col++) {
            ScoreChange sc = canvis.get(col);
            if (sc != null) {
                if (sc.beatFigure != null) colsTemps = MidiColumnes.colsTemps(q, sc.beatFigure);
                if (sc.nBeatsMeasure != null) { temps = sc.nBeatsMeasure; c = 0; t = 0; }
                else if (sc.colInBeatPhase != null || sc.measurePhase != null) {
                    c = sc.colInBeatPhase != null ? sc.colInBeatPhase : 0;
                    t = sc.measurePhase != null ? sc.measurePhase : 0;
                }
            }
            if (col == fins) return new int[]{c, t};
            if (++c >= colsTemps) { c = 0; if (++t >= temps) t = 0; }
        }
    }

    /** [CA] Tempo en negres per minut a una columna. / [EN] Quarter-note tempo at a column. */
    public double tempoDeNegra(int col) {
        ScoreChange v = vigent(col);
        return (double) MidiColumnes.colsTemps(q, vigent(0).beatFigure) * v.tempo / MidiColumnes.colsNegra(q, v.beatFigure);
    }

    /** [CA] El tempo de l'aplicació que fa sonar les negres a {@code bpm}. / [EN] App tempo for a quarter tempo. */
    public static int tempoPropi(double bpm, int q, int figuraBase, int figura) {
        return (int) Math.max(1, Math.round(bpm * MidiColumnes.colsNegra(q, figura) / MidiColumnes.colsTemps(q, figuraBase)));
    }

    // ── Seqüència → partitura ───────────────────────────────────────────────

    public static Partitura deSequencia(Sequence original, int q) throws InvalidMidiDataException {
        MidiColumnes mc = MidiColumnes.normalitza(original, q);
        Partitura p = new Partitura(q);
        Track[] tracks = mc.seq.getTracks();
        ScoreChange c0 = p.canvi(0);
        Integer tempo = null, clau = null, midiKey = null, num = null, den = null;
        char mode = 'M';
        Map<Integer, Integer> programes = new HashMap<>();
        for (Track tr : tracks) {
            for (int i = 0; i < tr.size(); i++) {
                MidiEvent e = tr.get(i);
                if (e.getMessage() instanceof ShortMessage) {
                    ShortMessage sm = (ShortMessage) e.getMessage();
                    if (sm.getCommand() == ShortMessage.PROGRAM_CHANGE) programes.putIfAbsent(sm.getChannel(), sm.getData1());
                }
                if (!(e.getMessage() instanceof MetaMessage)) continue;
                MetaMessage m = (MetaMessage) e.getMessage();
                byte[] d = m.getData();
                switch (m.getType()) {
                    case 0x51:
                        if (e.getTick() == 0) tempo = ((d[0] & 0xFF) << 16) | ((d[1] & 0xFF) << 8) | (d[2] & 0xFF);
                        break;
                    case 0x58: if (num == null) { num = (int) d[0]; den = 1 << d[1]; } break;
                    case 0x59: if (clau == null) { clau = (int) d[0]; mode = d[1] == 0 ? 'M' : 'm'; } break;
                    case 0x7F: {
                        String t = MidiColumnes.text(m);
                        if (t.startsWith("midiKey=")) midiKey = Integer.parseInt(t.substring(8).trim());
                        else if (t.startsWith("scaleMode=")) mode = t.charAt(10);
                        else if (t.startsWith("instruments")) programes.putAll(MyMidiScore.readInstruments(t.substring(12)));
                        break;
                    }
                    default:
                }
            }
        }
        if (den == null) { num = 4; den = 4; }
        c0.beatFigure = den;
        c0.nBeatsMeasure = Math.max(1, den == 8 ? num / 3 : num);
        double bpm = tempo == null ? 120 : 60000000.0 / tempo;
        c0.tempo = mc.tempoDeNegra && tempo != null ? tempoPropi(bpm, q, den, den) : (int) Math.round(bpm);
        c0.midiKey = midiKey != null ? midiKey : midiKey(clau == null ? 0 : clau, mode);
        c0.scaleMode = mode;

        int primera = MyMidiScore.isMetaTrack(tracks[0]) ? 1 : 0;
        Track t0 = tracks[0];
        for (int i = 0; i < t0.size(); i++) {
            MidiMessage msg = t0.get(i).getMessage();
            if (!(msg instanceof MetaMessage)) continue;
            MetaMessage m = (MetaMessage) msg;
            String t = MidiColumnes.text(m);
            int col = mc.col(t0.get(i).getTick());
            if (m.getType() == 0x03 && p.titol.isEmpty()) p.titol = t.startsWith("TITLE:") ? t.substring(6).trim() : t.trim();
            else if (m.getType() == 0x02) p.autor = t.startsWith("AUTHOR:") ? t.substring(7).trim() : t.trim();
            else if (m.getType() == 0x7F) {
                if (esAjust(t)) p.ajustos.add(t);
                else if (t.startsWith("CHANGEMAP:")) {
                    ScoreChange sc = new ScoreChange();
                    int c = sc.readMeta(t);
                    if (c >= 0) p.canvi(c).mergeFrom(sc);
                } else if (t.startsWith("CHORD:")) {
                    int k = t.lastIndexOf("::");
                    p.acords.put(col, basic(t.substring(6, k < 0 ? t.length() : k).trim()));
                }
            }
        }

        int normals = 0;
        for (int tr = primera; tr < tracks.length; tr++) {
            Pista pi = new Pista();
            int id = -1;
            Integer prog = null;
            Map<Integer, List<long[]>> actives = new HashMap<>();
            for (int i = 0; i < tracks[tr].size(); i++) {
                MidiEvent e = tracks[tr].get(i);
                if (e.getMessage() instanceof MetaMessage) {
                    MetaMessage m = (MetaMessage) e.getMessage();
                    String t = MidiColumnes.text(m);
                    if (m.getType() == 0x03) pi.nom = t;
                    else if (m.getType() == 0x05) pi.lletra(1).put(mc.col(e.getTick()), t);
                    else if (m.getType() == 0x7F && t.indexOf('=') > 0) {
                        String k = t.substring(0, t.indexOf('=')), v = t.substring(t.indexOf('=') + 1);
                        if (k.equals("id")) id = Integer.parseInt(v.trim());
                        else pi.dades.put(k, v);
                    }
                } else if (e.getMessage() instanceof ShortMessage) {
                    ShortMessage sm = (ShortMessage) e.getMessage();
                    int cmd = sm.getCommand();
                    if (cmd == ShortMessage.PROGRAM_CHANGE && prog == null) prog = sm.getData1();
                    if (cmd != ShortMessage.NOTE_ON && cmd != ShortMessage.NOTE_OFF) continue;
                    pi.canal = sm.getChannel();
                    int clauNota = sm.getData1();
                    if (cmd == ShortMessage.NOTE_ON && sm.getData2() > 0) {
                        actives.computeIfAbsent(clauNota, k -> new ArrayList<>()).add(new long[]{e.getTick(), sm.getData2()});
                    } else {
                        List<long[]> l = actives.get(clauNota);
                        if (l == null || l.isEmpty()) continue;
                        long[] on = l.remove(0);
                        int c = mc.col(on[0]);
                        pi.notes.add(new Nota(c, Math.max(1, mc.col(e.getTick()) - c), clauNota, (int) on[1]));
                    }
                }
            }
            if (id == ID_ACORDS) pi.id = ID_ACORDS;
            else if (id == ID_BATERIA) { pi.id = ID_BATERIA; pi.canal = 9; }
            else pi.id = normals++;
            if (pi.notes.isEmpty() && pi.dades.containsKey("currentChannel")) {
                pi.canal = Integer.parseInt(pi.dades.get("currentChannel").trim());
            }
            pi.programa = prog != null ? prog : programes.getOrDefault(pi.canal, 0);
            pi.notes.sort(Comparator.comparingInt((Nota n) -> n.col).thenComparingInt(n -> n.pitch));
            p.pistes.add(pi);
        }
        // La lletra pròpia mana sobre la 0x05, que només hi és per als altres programes.
        for (int i = 0; i < t0.size(); i++) {
            if (!(t0.get(i).getMessage() instanceof MetaMessage)) continue;
            MetaMessage m = (MetaMessage) t0.get(i).getMessage();
            if (m.getType() != 0x7F) continue;
            String t = MidiColumnes.text(m);
            int k = t.indexOf("::text=");
            if (!t.startsWith("LYRIC:") || k < 0) continue;
            int pista = -1, col = -1, estrofa = 1;
            for (String s : t.substring(6, k).split("::")) {
                if (s.startsWith("track=")) pista = Integer.parseInt(s.substring(6));
                else if (s.startsWith("col=")) col = Integer.parseInt(s.substring(4));
                else if (s.startsWith("verse=")) estrofa = Integer.parseInt(s.substring(6));
            }
            Pista pi = p.pista(pista);
            if (pi != null && col >= 0) pi.lletra(estrofa).put(col, t.substring(k + 7));
        }
        return p;
    }

    /** [CA] La tònica d'una armadura, prop del do central (de 59 a 70). / [EN] Tonic of a key signature. */
    static int midiKey(int quintes, char mode) {
        int pc = Math.floorMod(quintes * 7 + (mode == 'm' ? 9 : 0), 12);
        return pc == 11 ? 59 : 60 + pc;
    }

    public Pista pista(int id) {
        for (Pista p : pistes) if (p.id == id) return p;
        return null;
    }

    /** [CA] El text de l'acord sense la «info», que en els acords amb intervals n'és una còpia. */
    private static String basic(String t) {
        return Chord.fromStored(t).basicString();
    }

    // ── Partitura → seqüència ───────────────────────────────────────────────

    /**
     * [CA] La seqüència que {@code readMidiScore} sap llegir, amb totes les
     * metadades pròpies.
     * [EN] The sequence {@code readMidiScore} reads, with all the app's own metadata.
     */
    public Sequence aSequencia() throws InvalidMidiDataException {
        final int tpc = 20;
        ScoreChange c0 = vigent(0);
        Sequence s = new Sequence(Sequence.PPQ, tpc * MidiColumnes.colsNegra(q, c0.beatFigure));
        Track t0 = s.createTrack();
        int mpq = (int) Math.round(60000000.0 / tempoDeNegra(0));
        t0.add(new MidiEvent(new MetaMessage(0x51, new byte[]{(byte) (mpq >> 16), (byte) (mpq >> 8), (byte) mpq}, 3), 0));
        int num = c0.beatFigure == 8 ? c0.nBeatsMeasure * 3 : c0.nBeatsMeasure;
        t0.add(new MidiEvent(new MetaMessage(0x58, new byte[]{(byte) num,
            (byte) Integer.numberOfTrailingZeros(c0.beatFigure), 24, 8}, 4), 0));
        byte[] ks = {(byte) ToneRange.getKeySignatureIndex(c0.midiKey, c0.scaleMode), (byte) (c0.scaleMode == 'M' ? 0 : 1)};
        t0.add(new MidiEvent(new MetaMessage(0x59, ks, 2), 0));
        t0.add(new MidiEvent(MidiColumnes.meta(0x03, "TITLE:" + titol), 0));
        t0.add(new MidiEvent(MidiColumnes.meta(0x02, "AUTHOR:" + autor), 0));
        for (String a : ajustos) t0.add(new MidiEvent(MidiColumnes.meta(0x7F, a), 0));
        for (String a : new String[]{"midiKey=" + c0.midiKey, "scaleMode=" + c0.scaleMode,
            "nColsQuarter=" + q, MidiColumnes.TICKS_PER_COL + tpc}) {
            t0.add(new MidiEvent(MidiColumnes.meta(0x7F, a), 0));
        }
        Map<Integer, Integer> inst = new TreeMap<>();
        for (Pista p : pistes) if (!p.esBateria()) inst.put(p.canal, p.programa);
        t0.add(new MidiEvent(MidiColumnes.meta(0x7F, "instruments=" + inst), 0));
        Integer anterior = null;
        for (Integer col : acords.descendingKeySet()) {
            int n = anterior == null ? 1 : anterior - col;
            t0.add(new MidiEvent(MidiColumnes.meta(0x7F, "CHORD:" + acords.get(col) + "::" + n), (long) col * tpc));
            anterior = col;
        }
        for (Map.Entry<Integer, ScoreChange> e : canvis.entrySet()) {
            if (!e.getValue().isEmpty())
                t0.add(new MidiEvent(MidiColumnes.meta(0x7F, e.getValue().toMeta(e.getKey())), (long) e.getKey() * tpc));
        }
        List<Pista> ordre = new ArrayList<>(pistes);
        ordre.sort(Comparator.comparingInt(p -> p.id));
        for (Pista p : ordre) {
            Track t = s.createTrack();
            t.add(new MidiEvent(new MetaMessage(0x59, ks, 2), 0));
            t.add(new MidiEvent(MidiColumnes.meta(0x03, p.nom), 0));
            t.add(new MidiEvent(MidiColumnes.meta(0x7F, "id=" + p.id), 0));
            Map<String, String> dades = new LinkedHashMap<>(p.dades);
            dades.put("currentChannel", "" + p.canal);
            dades.put("canals", "[" + p.canal + "]");
            for (Map.Entry<String, String> d : dades.entrySet())
                t.add(new MidiEvent(MidiColumnes.meta(0x7F, d.getKey() + "=" + d.getValue()), 0));
            if (!p.esBateria()) t.add(new MidiEvent(new ShortMessage(ShortMessage.PROGRAM_CHANGE, p.canal, p.programa, 0), 0));
            // Els NOTE_OFF abans: Track.add conserva l'ordre d'arribada dins d'un mateix tick, i una
            // nota repetida s'ha d'apagar abans de tornar a començar.
            for (Nota n : p.notes) t.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_OFF, p.canal, n.pitch, 0), (long) n.fi() * tpc));
            for (Nota n : p.notes) t.add(new MidiEvent(new ShortMessage(ShortMessage.NOTE_ON, p.canal, n.pitch, Math.max(1, n.vel)), (long) n.col * tpc));
            for (Map.Entry<Integer, TreeMap<Integer, String>> v : p.estrofes.entrySet())
                for (Map.Entry<Integer, String> l : v.getValue().entrySet()) {
                    long tick = (long) l.getKey() * tpc;
                    t0.add(new MidiEvent(MidiColumnes.meta(0x7F, "LYRIC:track=" + p.id + "::col=" + l.getKey()
                            + (v.getKey() > 1 ? "::verse=" + v.getKey() : "") + "::text=" + l.getValue()), tick));
                    if (v.getKey() == 1 && p.id < ID_ACORDS) t.add(new MidiEvent(MidiColumnes.meta(0x05, l.getValue()), tick));
                }
        }
        return s;
    }
}
