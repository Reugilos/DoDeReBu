package dodecagraphone.model.mxl;

import dodecagraphone.model.component.MyGridScore.ScoreChange;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Sequence;
import javax.sound.midi.Track;

/**
 * [CA] Posa una seqüència MIDI en les columnes d'ara. La resolució de la graella
 * (columnes per negra) pot no ser la que hi havia quan es va desar el fitxer —fins
 * a la 5.0 eren 12, ara 24—, i un MIDI d'un altre programa no en porta cap. Aquí
 * s'escalen els ticks, i les columnes que els textos propis porten escrites
 * ({@code CHANGEMAP}, {@code LYRIC}, {@code CHORD}), perquè una columna sigui sempre
 * un nombre enter de ticks. No depèn de la interfície.
 * <p>
 * [EN] Converts a MIDI sequence to the current columns: scales the ticks and the
 * columns written in the app's own texts, so that a column is always a whole
 * number of ticks.
 */
public final class MidiColumnes {

    /** [CA] Metadada amb els ticks d'una columna. / [EN] Meta text with the ticks per column. */
    public static final String TICKS_PER_COL = "ticksPerCol=";
    /** [CA] Resolució dels fitxers propis que no en diuen cap. / [EN] Resolution of own files that state none. */
    private static final int Q_ANTIC = 12;

    /** [CA] La seqüència ja en columnes. / [EN] The converted sequence. */
    public final Sequence seq;
    public final int ticksPerCol;
    /** [CA] Cert si el tempo 0x51 és de negres (i no del temps del compàs, com als fitxers propis
     *  antics). / [EN] True if the 0x51 tempo counts quarters. */
    public final boolean tempoDeNegra;

    private MidiColumnes(Sequence seq, int ticksPerCol, boolean tempoDeNegra) {
        this.seq = seq;
        this.ticksPerCol = ticksPerCol;
        this.tempoDeNegra = tempoDeNegra;
    }

    /** [CA] Columnes d'una negra en un compàs de denominador donat. / [EN] Columns of a quarter note. */
    public static int colsNegra(int q, int figura) {
        return figura == 8 ? q : Math.max(1, q * figura / 4);
    }

    /** [CA] Columnes d'un temps del compàs. / [EN] Columns of a beat. */
    public static int colsTemps(int q, int figura) {
        return figura == 8 ? (int) (q * 1.5) : q;
    }

    public int col(long tick) {
        return (int) ((tick + ticksPerCol / 2) / ticksPerCol);
    }

    public int ultimaCol() {
        long t = 0;
        for (Track tr : seq.getTracks()) if (tr.size() > 0) t = Math.max(t, tr.get(tr.size() - 1).getTick());
        return col(t);
    }

    /**
     * [CA] El text d'una metadada. Els de l'aplicació van en UTF-8, però molts programes (i
     * eines per fer MIDI) els escriuen en Latin-1: si no és UTF-8 vàlid, es llegeix així.
     * [EN] A meta event's text: UTF-8 or, when it is not valid UTF-8, Latin-1 (Windows-1252).
     */
    public static String text(MetaMessage m) {
        byte[] b = m.getData();
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString();
        } catch (java.nio.charset.CharacterCodingException e) {
            return new String(b, java.nio.charset.Charset.forName("windows-1252"));
        }
    }

    static MetaMessage meta(int tipus, String text) throws InvalidMidiDataException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        return new MetaMessage(tipus, b, b.length);
    }

    /**
     * [CA] Converteix la seqüència a {@code q} columnes per negra.
     * [EN] Converts the sequence to {@code q} columns per quarter note.
     */
    public static MidiColumnes normalitza(Sequence s, int q) throws InvalidMidiDataException {
        int qFitxer = 0, tpc = 0, figura = 0;
        boolean propi = false;
        for (Track tr : s.getTracks()) {
            for (int i = 0; i < tr.size(); i++) {
                if (!(tr.get(i).getMessage() instanceof MetaMessage)) continue;
                MetaMessage m = (MetaMessage) tr.get(i).getMessage();
                if (m.getType() == 0x58 && figura == 0) figura = 1 << m.getData()[1];
                if (m.getType() != 0x7F) continue;
                String t = text(m);
                if (t.startsWith("nColsQuarter=")) { qFitxer = Integer.parseInt(t.substring(13).trim()); propi = true; }
                else if (t.startsWith(TICKS_PER_COL)) { tpc = Integer.parseInt(t.substring(TICKS_PER_COL.length()).trim()); propi = true; }
                else if (t.startsWith("CHORD:") || t.startsWith("LYRIC:") || t.startsWith("CHANGEMAP:")
                        || t.startsWith("noteDisplayMode=")) propi = true;
            }
        }
        if (figura == 0) figura = 4;
        boolean nou = tpc > 0;
        long num, den;                       // tick nou = tick * num; ticksPerCol nou = den
        if (!propi) {
            num = colsNegra(q, figura);
            den = Math.max(1, s.getResolution());
            qFitxer = q;
        } else {
            if (qFitxer <= 0) qFitxer = Q_ANTIC;
            if (tpc <= 0) {
                // La fórmula amb què s'escrivien fins a la 5.0 (també en 6/8, on no era musical).
                tpc = Math.max(1, s.getResolution() / Math.max(1, colsTemps(qFitxer, figura) * figura / 4));
            }
            if (qFitxer == q) return new MidiColumnes(s, tpc, nou);
            long g = mcd(q, qFitxer);
            num = q / g;
            den = tpc * (qFitxer / g);
        }
        List<MidiEvent> titols = new ArrayList<>();
        Sequence r = new Sequence(s.getDivisionType(), s.getResolution());
        for (Track tr : s.getTracks()) {
            Track nt = r.createTrack();
            for (int i = 0; i < tr.size(); i++) {
                MidiEvent e = tr.get(i);
                MidiMessage m = e.getMessage();
                if (m instanceof MetaMessage) {
                    MetaMessage mm = (MetaMessage) m;
                    if (mm.getType() == 0x2F) continue;     // el posa la pista
                    if (!propi && mm.getType() == 0x06) {   // els marcadors d'un altre programa són títols de part
                        ScoreChange sc = new ScoreChange();
                        sc.part = ScoreChange.netejaPart(text(mm));
                        long col = Math.round((double) e.getTick() * num / den);
                        if (sc.part != null) titols.add(new MidiEvent(meta(0x7F, sc.toMeta((int) col)), col * den));
                    }
                    if (propi && mm.getType() == 0x7F) m = escalaText(mm, qFitxer, q);
                }
                nt.add(new MidiEvent(m, e.getTick() * num));
            }
        }
        for (MidiEvent e : titols) r.getTracks()[0].add(e);
        return new MidiColumnes(r, (int) den, nou || !propi);
    }

    private static long mcd(long a, long b) {
        return b == 0 ? a : mcd(b, a % b);
    }

    private static int escala(int col, int de, int a) {
        return (int) Math.round((double) col * a / de);
    }

    private static MetaMessage escalaText(MetaMessage m, int de, int a) throws InvalidMidiDataException {
        String t = text(m);
        if (t.startsWith("nColsQuarter=")) return meta(0x7F, "nColsQuarter=" + a);
        if (t.startsWith("CHANGEMAP:") || t.startsWith("LYRIC:")) {
            // La lletra va l'última i pot portar qualsevol text: només es toca el que hi ha abans.
            int lletra = t.startsWith("LYRIC:") ? t.indexOf("::text=") : -1;
            String cos = lletra >= 0 ? t.substring(0, lletra) : t;
            String cua = lletra >= 0 ? t.substring(lletra) : "";
            int dosPunts = cos.indexOf(':') + 1;
            StringBuilder sb = new StringBuilder(cos.substring(0, dosPunts));
            String[] parts = cos.substring(dosPunts).split("::");
            for (int i = 0; i < parts.length; i++) {
                String p = parts[i];
                if (p.startsWith("col=")) p = "col=" + escala(Integer.parseInt(p.substring(4)), de, a);
                else if (p.startsWith("colInBeatPhase=")) p = "colInBeatPhase=" + escala(Integer.parseInt(p.substring(15)), de, a);
                else if (p.startsWith("nColsQuarter=")) p = "nColsQuarter=" + a;
                sb.append(i > 0 ? "::" : "").append(p);
            }
            return meta(0x7F, sb + cua);
        }
        if (t.startsWith("CHORD:")) {
            int k = t.lastIndexOf("::");
            if (k > 0) {
                try { return meta(0x7F, t.substring(0, k + 2) + escala(Integer.parseInt(t.substring(k + 2).trim()), de, a)); }
                catch (NumberFormatException e) { return m; }
            }
        }
        return m;
    }
}
