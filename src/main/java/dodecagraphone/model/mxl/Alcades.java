package dodecagraphone.model.mxl;

/** [CA] Com s'escriu una alçada segons l'armadura. / [EN] Spelling of a pitch in a key. */
final class Alcades {

    private Alcades() {}

    /** Pas (0 = do … 6 = si) de cada posició del cercle de quintes, començant per fa. */
    private static final int[] PAS = {3, 0, 4, 1, 5, 2, 6};
    private static final int[] SEMITONS = {0, 2, 4, 5, 7, 9, 11};

    /**
     * [CA] Pas i alteració d'una classe d'alçada.
     * @param acord [CA] cert per a arrels d'acord, que prefereixen els bemolls / [EN] true for chord roots
     */
    static int[] pasIAlteracio(int pc, int fifths, boolean acord) {
        int baix = fifths - (acord ? 5 : 3);
        int pos = Math.floorMod(pc * 7, 12);              // do = 0, sol = 1…
        while (pos < baix) pos += 12;
        while (pos >= baix + 12) pos -= 12;
        int pas = PAS[Math.floorMod(pos + 1, 7)];
        return new int[]{pas, Math.floorDiv(pos + 1, 7)};
    }

    /** [CA] {@code <step>…<octave>} d'una nota MIDI. / [EN] Pitch elements of a MIDI note. */
    static String xml(int midi, int fifths) {
        int[] sa = pasIAlteracio(Math.floorMod(midi, 12), fifths, false);
        int octava = Math.floorDiv(midi - sa[1], 12) - 1;
        return "<step>" + "CDEFGAB".charAt(sa[0]) + "</step>" + (sa[1] != 0 ? "<alter>" + sa[1] + "</alter>" : "")
                + "<octave>" + octava + "</octave>";
    }

    static int semitons(int pas) { return SEMITONS[pas]; }
}
