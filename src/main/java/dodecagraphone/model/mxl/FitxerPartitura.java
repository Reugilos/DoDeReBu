package dodecagraphone.model.mxl;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;

/**
 * [CA] Obre i desa partitures: tria el format per l'extensió final del nom, {@code .mid}
 * (MIDI) o {@code .mxl}, {@code .musicxml} i {@code .xml} (MusicXML). La graella no en sap
 * res: sempre rep i dona la mateixa seqüència, amb les repeticions plegades.
 * <p>
 * [EN] Opens and saves scores, choosing the format by the final extension. The grid always
 * takes and gives the same sequence, with folded repeats.
 */
public final class FitxerPartitura {

    /** [CA] La seqüència ja en columnes. / [EN] The sequence, in columns. */
    public final MidiColumnes columnes;
    /** [CA] Notes de l'MXL que no queien en cap columna. / [EN] MXL notes that had to be rounded. */
    public final int arrodonides;
    /** [CA] Compassos com 5/8, que es llegeixen amb la corxera per temps. / [EN] Irregular meters. */
    public final Set<String> irregulars;

    private FitxerPartitura(MidiColumnes columnes, int arrodonides, Set<String> irregulars) {
        this.columnes = columnes;
        this.arrodonides = arrodonides;
        this.irregulars = irregulars;
    }

    private static String extensio(String nom) {
        return nom.substring(nom.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    /** [CA] Cert per a {@code .mxl}, {@code .musicxml} i {@code .xml}. / [EN] True for MusicXML names. */
    public static boolean esMusicXml(String nom) {
        return Set.of("mxl", "musicxml", "xml").contains(extensio(nom));
    }

    /** [CA] Cert si l'aplicació sap obrir un fitxer amb aquest nom. / [EN] True if the app can open it. */
    public static boolean esPartitura(String nom) {
        return esMusicXml(nom) || Set.of("mid", "midi").contains(extensio(nom));
    }

    /**
     * @param q     [CA] columnes per negra / [EN] columns per quarter
     * @param volum [CA] volum quan el fitxer no en diu cap / [EN] volume when the file states none
     */
    public static FitxerPartitura obre(File f, int q, int volum) throws IOException, InvalidMidiDataException {
        if (!esMusicXml(f.getName()))
            return new FitxerPartitura(MidiColumnes.normalitza(MidiPlegat.obre(MidiSystem.getSequence(f)), q), 0, new TreeSet<>());
        MxlLector l = new MxlLector(q, volum);
        Partitura p;
        try { p = l.llegeix(f); }
        catch (RuntimeException e) { throw new IOException(e.toString(), e); }   // un fitxer mal fet no ha d'aturar res
        return new FitxerPartitura(MidiColumnes.normalitza(p.aSequencia(), q), l.arrodonides, l.compassosIrregulars);
    }

    /**
     * [CA] Desa la seqüència de la graella. Torna les síl·labes que no s'han pogut desar perquè no
     * tenen cap nota (només en MusicXML).
     * [EN] Saves the grid's sequence. Returns the number of syllables lost for lack of a note.
     */
    public static int desa(Sequence s, File f, int q) throws IOException, InvalidMidiDataException {
        if (!esMusicXml(f.getName())) {
            MidiSystem.write(MidiPlegat.perDesar(s, q), 1, f);
            return 0;
        }
        MxlEscriptor e = new MxlEscriptor(Partitura.deSequencia(s, q));
        if (extensio(f.getName()).equals("mxl")) e.desa(f);
        else java.nio.file.Files.writeString(f.toPath(), e.xml());
        return e.lletraPerduda;
    }
}
