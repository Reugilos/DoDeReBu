package dodecagraphone.model.mxl;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;

/**
 * [CA] Una partitura amb marques de repetició, dins d'un MIDI. El MIDI no sap de
 * repeticions: les notes s'hi desen <b>desplegades</b>, perquè qualsevol programa la
 * toqui sencera, i la partitura plegada hi va a dins, comprimida, en una metadada
 * ({@link #CLAU}). En obrir-lo es recupera la plegada, tret que un altre programa n'hagi
 * canviat les notes: aleshores no coincideix la suma i mana el que se sent.
 * <p>
 * [EN] A score with repeat marks inside a MIDI file. The notes are saved unfolded, so
 * that any program plays the whole piece, and the folded score travels in a meta text.
 * If another program changed the notes, the checksum fails and the notes win.
 */
public final class MidiPlegat {

    public static final String CLAU = "PLEGAT:";
    private static final int MAX_BYTES = 64 * 1024 * 1024;

    private MidiPlegat() {}

    /** [CA] La seqüència per desar. Sense marques de repetició, torna la mateixa. / [EN] The sequence to save. */
    public static Sequence perDesar(Sequence plegada, int q) throws InvalidMidiDataException, IOException {
        Partitura p = Partitura.deSequencia(plegada, q);
        if (!Repeticions.nHiHa(p.canvis)) {
            marcadors(plegada, p);
            return plegada;
        }
        Partitura d = p.desplega();
        Sequence s = d.aSequencia();
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (GZIPOutputStream z = new GZIPOutputStream(b)) { MidiSystem.write(plegada, 1, z); }
        s.getTracks()[0].add(new MidiEvent(MidiColumnes.meta(0x7F, CLAU + suma(s) + ":" + Base64.getEncoder().encodeToString(b.toByteArray())), 0));
        marcadors(s, d);
        return s;
    }

    /**
     * [CA] Els títols de les parts, també com a marcadors estàndard (0x06), perquè els vegin
     * els altres programes. En obrir, manen els de {@code CHANGEMAP}.
     * [EN] Section titles also go as standard markers (0x06), for other programs.
     */
    private static void marcadors(Sequence s, Partitura p) throws InvalidMidiDataException {
        long tpc = MidiColumnes.normalitza(s, p.q).ticksPerCol;
        for (java.util.Map.Entry<Integer, dodecagraphone.model.component.MyGridScore.ScoreChange> e : p.canvis.entrySet())
            if (e.getValue().part != null)
                s.getTracks()[0].add(new MidiEvent(MidiColumnes.meta(0x06, e.getValue().part), e.getKey() * tpc));
    }

    /** [CA] La partitura plegada, si el fitxer la porta i les notes són les mateixes. / [EN] The folded score, if any. */
    public static Sequence obre(Sequence s) {
        if (s.getTracks().length == 0) return s;
        Track t = s.getTracks()[0];
        for (int i = 0; i < t.size(); i++) {
            MidiMessage m = t.get(i).getMessage();
            if (!(m instanceof MetaMessage) || ((MetaMessage) m).getType() != 0x7F) continue;
            String x = MidiColumnes.text((MetaMessage) m);
            if (!x.startsWith(CLAU)) continue;
            int k = x.indexOf(':', CLAU.length());
            if (k < 0 || !x.substring(CLAU.length(), k).equals(suma(s))) return s;
            try (GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(x.substring(k + 1))))) {
                byte[] b = z.readNBytes(MAX_BYTES);
                return MidiSystem.getSequence(new ByteArrayInputStream(b));
            } catch (IOException | InvalidMidiDataException | IllegalArgumentException e) {
                return s;
            }
        }
        return s;
    }

    /** [CA] Suma de les notes: quan, on i quina. / [EN] Checksum of the notes. */
    private static String suma(Sequence s) {
        List<String> l = new ArrayList<>();
        for (Track t : s.getTracks()) for (int i = 0; i < t.size(); i++) {
            if (!(t.get(i).getMessage() instanceof ShortMessage)) continue;
            ShortMessage m = (ShortMessage) t.get(i).getMessage();
            boolean on = m.getCommand() == ShortMessage.NOTE_ON && m.getData2() > 0;
            if (on || m.getCommand() == ShortMessage.NOTE_ON || m.getCommand() == ShortMessage.NOTE_OFF)
                l.add(t.get(i).getTick() + "," + m.getChannel() + "," + m.getData1() + "," + on);
        }
        Collections.sort(l);
        CRC32 c = new CRC32();
        c.update((s.getResolution() + l.toString()).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        return Long.toHexString(c.getValue());
    }
}
