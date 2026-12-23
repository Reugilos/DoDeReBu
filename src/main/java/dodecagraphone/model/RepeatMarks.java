package dodecagraphone.model;

import java.util.Collection;
import java.util.Comparator;
import java.util.TreeSet;

/**
 * [CA] Vocabulari de les marques de repetició del carril de marques. La partitura
 * s'escriu <b>plegada</b>, com al MuseScore: la música que es repeteix hi és un sol cop,
 * i el reproductor segueix les marques. Viuen a {@code ScoreChange.repeats}, com a
 * cadenes curtes, i van sempre a la frontera entre columnes: les que tanquen
 * ({@link #BACK}, {@link #TO_CODA}, {@link #FINE}, els salts) tanquen el que acaba just
 * abans de la columna, i les que obren ({@link #START}, {@link #SEGNO}, {@link #CODA},
 * les caselles) obren el que hi comença. Una casella per a dues passades («1, 2.») són
 * dues marques a la mateixa columna.
 * <p>
 * [EN] Vocabulary of the repeat marks. The score is written <b>folded</b>, as in
 * MuseScore, and the player follows the marks. Closing marks close what ends right
 * before their column, opening marks open what starts there.
 */
public final class RepeatMarks {

    private RepeatMarks() {}

    /** [CA] Inici de repetició. / [EN] Repeat start. */
    public static final String START = "start";
    /** [CA] Final de repetició; {@code back3} vol dir que sona tres vegades. / [EN] Repeat end; {@code back3} = three times. */
    public static final String BACK = "back";
    /** [CA] Prefix de casella: {@code end1}, {@code end2}… / [EN] Ending prefix. */
    public static final String ENDING = "end";
    /** [CA] Final de l'última casella. / [EN] End of the last ending. */
    public static final String ENDING_STOP = "endstop";
    public static final String SEGNO = "segno";
    public static final String CODA = "coda";
    public static final String TO_CODA = "tocoda";
    public static final String FINE = "fine";
    public static final String DC = "dc";
    public static final String DC_FINE = "dcfine";
    public static final String DC_CODA = "dccoda";
    public static final String DS = "ds";
    public static final String DS_FINE = "dsfine";
    public static final String DS_CODA = "dscoda";

    /** [CA] Ordre dins d'una columna: primer el que tanca. / [EN] Order in a column: closers first. */
    public static final Comparator<String> ORDER =
            Comparator.comparingInt(RepeatMarks::rank).thenComparing(Comparator.naturalOrder());

    private static int rank(String t) {
        switch (t) {
            case TO_CODA: return 0;
            case ENDING_STOP: return 1;
            case FINE: return 3;
            case SEGNO: return 5;
            case CODA: return 6;
            case START: return 7;
            default: return times(t) > 0 ? 2 : isJump(t) ? 4 : 8;
        }
    }

    /** [CA] Cert si és un D.C. o un D.S. / [EN] True for D.C. and D.S. marks. */
    public static boolean isJump(String t) {
        return t.startsWith("dc") || t.startsWith("ds");
    }

    /**
     * [CA] Cert si la marca tanca el compàs d'abans de la seva columna (final de
     * repetició o de casella, Fine, To Coda i els salts); les altres obren el de després.
     * [EN] True if the mark closes the measure before its column.
     */
    public static boolean isCloser(String t) {
        return rank(t) <= 4;
    }

    /** [CA] Vegades que sona la repetició que tanca la marca, o 0 si no en tanca cap. / [EN] Total passes, or 0. */
    public static int times(String t) {
        if (t.equals(BACK)) return 2;
        if (!t.startsWith(BACK)) return 0;
        try { return Math.max(0, Integer.parseInt(t.substring(BACK.length()))); }
        catch (NumberFormatException e) { return 0; }
    }

    /** [CA] La marca de final de repetició per a {@code n} vegades. / [EN] The repeat end for {@code n} passes. */
    public static String back(int n) {
        return n > 2 ? BACK + n : BACK;
    }

    /** [CA] El número de casella, o 0 si no n'és cap. / [EN] The ending number, or 0. */
    public static int endingNumber(String t) {
        if (!t.startsWith(ENDING) || t.equals(ENDING_STOP)) return 0;
        try { return Integer.parseInt(t.substring(ENDING.length())); }
        catch (NumberFormatException e) { return 0; }
    }

    /** [CA] Cert si és una marca coneguda. / [EN] True for a known mark. */
    public static boolean isKnown(String t) {
        switch (t) {
            case START: case ENDING_STOP: case SEGNO: case CODA: case TO_CODA: case FINE:
            case DC: case DC_FINE: case DC_CODA: case DS: case DS_FINE: case DS_CODA: return true;
            default: return endingNumber(t) > 0 || times(t) > 1;
        }
    }

    public static TreeSet<String> newSet() {
        return new TreeSet<>(ORDER);
    }

    public static TreeSet<String> parse(String text) {
        TreeSet<String> r = newSet();
        for (String t : text.split(",")) if (isKnown(t.trim())) r.add(t.trim());
        return r;
    }

    public static String format(Collection<String> marks) {
        return String.join(",", marks);
    }

    /**
     * [CA] Rètol curt per al carril. El segno i la coda els dibuixa DrawKit
     * ({@code {segno}}, {@code {coda}}).
     * [EN] Short label for the lane; DrawKit draws the segno and coda signs.
     */
    public static String label(String t) {
        switch (t) {
            case START: return "{|:}";
            case BACK: return "{:|}";
            case ENDING_STOP: return "{fi}";
            case SEGNO: return "{segno}";
            case CODA: return "{coda}";
            case TO_CODA: return "To {coda}";
            case FINE: return "Fine";
            case DC: return "D.C.";
            case DC_FINE: return "D.C. al Fine";
            case DC_CODA: return "D.C. al Coda";
            case DS: return "D.S.";
            case DS_FINE: return "D.S. al Fine";
            case DS_CODA: return "D.S. al Coda";
            default: return times(t) > 2 ? "{:|} \u00D7" + times(t) : "[" + endingNumber(t) + ".";
        }
    }
}
