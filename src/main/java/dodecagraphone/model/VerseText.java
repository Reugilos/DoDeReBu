package dodecagraphone.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * [CA] Munta la lletra d'una cançó en vers a partir de les síl·labes i de quan es canten:
 * enganxa les síl·labes de cada paraula i talla els versos per la puntuació, les
 * majúscules i les pauses del cant.
 * <p>
 * [EN] Lays out a song's lyrics as verse from its syllables and their times: joins the
 * syllables of each word and breaks lines at punctuation, capitals and singing pauses.
 *
 * @author Claude IA
 * @version 5.0
 */
public final class VerseText {

    /** [CA] Llargada a partir de la qual un vers es parteix encara que els senyals siguin febles. / [EN] Longest line. */
    private static final int MAX_LINIA = 46;
    /** [CA] Punts que calen per canviar de vers. / [EN] Score needed to break a line. */
    private static final int LLINDAR = 3;

    private static final class Mot {
        final String text;
        final int inici, ultima, sil;
        /** [CA] Síl·labes que ja s'havien cantat, i totes. / [EN] Syllables already sung, and all. */
        final int repetides, totes;
        Mot(String text, int inici, int ultima, int sil, int repetides, int totes) {
            this.text = text; this.inici = inici; this.ultima = ultima; this.sil = sil;
            this.repetides = repetides; this.totes = totes;
        }
    }

    private final StringBuilder tot = new StringBuilder();
    private final List<String> sil = new ArrayList<>();
    private final List<Integer> quan = new ArrayList<>();
    private final List<Boolean> repetida = new ArrayList<>();
    private final List<Integer> salts = new ArrayList<>();
    /** [CA] Els versos que ja han sortit, només amb les lletres. / [EN] Lines already output, letters only. */
    private final java.util.Set<String> sortits = new java.util.HashSet<>();

    /**
     * [CA] Afegeix una síl·laba, cantada a la columna {@code temps} del recorregut.
     * [EN] Adds a syllable sung at {@code temps}.
     *
     * @param jaCantada [CA] cert si una volta d'abans ja ha cantat aquest mateix tros de la
     *                  partitura; el vers no tornarà a sortir / [EN] true when an earlier pass
     *                  already sang this very passage; its line is not output again
     */
    public void sillaba(String text, int temps, boolean jaCantada) {
        String t = text.trim();
        if (t.isEmpty()) return;
        sil.add(t);
        quan.add(temps);
        repetida.add(jaCantada);
    }

    /**
     * [CA] La música salta aquí (una volta nova): si hi ha un final de vers a prop, hi va
     * la línia en blanc. No es talla al salt mateix perquè l'anacrusi de la volta nova
     * es canta abans. / [EN] The music jumps here: the nearest line end becomes a stanza break.
     */
    public void salt() {
        salts.add(sil.size());
    }

    /** [CA] Tanca l'estrofa: el que ve va darrere d'una línia en blanc. / [EN] Ends the stanza. */
    public void estrofa() {
        if (sil.isEmpty()) return;
        List<String> v = versos();
        while (!v.isEmpty() && v.get(v.size() - 1).isEmpty()) v.remove(v.size() - 1);
        if (tot.length() > 0 && !v.isEmpty()) tot.append('\n');
        for (String l : v) tot.append(l).append('\n');
        sil.clear();
        quan.clear();
        repetida.clear();
        salts.clear();
    }

    /** [CA] La lletra sencera. / [EN] The whole text. */
    public String text() {
        estrofa();
        return tot.toString();
    }

    private List<String> versos() {
        List<Mot> mots = new ArrayList<>();
        StringBuilder mot = new StringBuilder();
        int inici = 0, rep = 0, totes = 0;
        for (int i = 0; i < sil.size(); i++) {
            String t = sil.get(i);
            if (mot.length() == 0) { inici = quan.get(i); rep = 0; totes = 0; }
            totes++;
            if (repetida.get(i)) rep++;
            boolean segueix = i + 1 < sil.size() && t.length() > 1 && t.endsWith("-");
            mot.append(segueix ? t.substring(0, t.length() - 1) : t);
            if (segueix) continue;
            mots.add(new Mot(mot.toString(), inici, quan.get(i), i, rep, totes));
            mot.setLength(0);
        }
        int n = mots.size();
        List<Integer> passos = new ArrayList<>();
        for (int i = 1; i < sil.size(); i++) passos.add(quan.get(i) - quan.get(i - 1));
        Collections.sort(passos);
        int normal = passos.isEmpty() ? 1 : Math.max(1, passos.get(passos.size() / 2));
        int[] punts = new int[n];                       // punts per tallar DAVANT del mot i
        for (int i = 1; i < n; i++) {
            String a = mots.get(i - 1).text;
            char fi = a.charAt(a.length() - 1);
            if (".!?…".indexOf(fi) >= 0) punts[i] += 4;
            else if (",;:".indexOf(fi) >= 0) punts[i] += 2;
            String b = mots.get(i).text;
            int k = 0;
            while (k < b.length() && !Character.isLetter(b.charAt(k))) k++;
            if (k < b.length() && Character.isUpperCase(b.charAt(k)) && !b.equals("I")) punts[i] += 2;
            double pausa = (mots.get(i).inici - mots.get(i - 1).ultima) / (double) normal;
            punts[i] += pausa >= 3 ? 3 : pausa >= 2 ? 2 : pausa >= 1.5 && punts[i] > 2 ? 1 : 0;
        }
        java.util.Set<Integer> blancs = new java.util.HashSet<>();
        for (int s : salts) {
            int m = 0;
            while (m < n && mots.get(m).sil < s) m++;       // el primer mot cantat després del salt
            int millor = -1;
            for (int i = Math.max(1, m - 5); i <= Math.min(n - 1, m + 1); i++) {
                if (punts[i] >= 2 && (millor < 0 || punts[i] > punts[millor]
                        || punts[i] == punts[millor] && Math.abs(i - m) < Math.abs(millor - m))) millor = i;
            }
            if (millor > 0) { blancs.add(millor); punts[millor] += LLINDAR; }
        }
        List<String> r = new ArrayList<>();
        int de = 0;
        for (int i = 1; i <= n; i++) {
            if (i < n && (punts[i] < LLINDAR || i - de < 2 || (n - i < 2 && punts[i] < LLINDAR + 1))) continue;
            parteix(mots, punts, de, i, r);
            if (blancs.contains(i) && !r.isEmpty() && !r.get(r.size() - 1).isEmpty()) r.add("");
            de = i;
        }
        return r;
    }

    private void parteix(List<Mot> mots, int[] punts, int a, int b, List<String> r) {
        StringBuilder l = new StringBuilder();
        for (int i = a; i < b; i++) l.append(i > a ? " " : "").append(mots.get(i).text);
        if (l.length() > MAX_LINIA && b - a > 3) {
            int millor = -1;
            for (int i = a + 2; i <= b - 2; i++) {
                if (punts[i] == 0) continue;
                if (millor < 0 || punts[i] > punts[millor]
                        || punts[i] == punts[millor] && Math.abs(2 * i - a - b) < Math.abs(2 * millor - a - b)) millor = i;
            }
            if (millor > 0) {
                parteix(mots, punts, a, millor, r);
                parteix(mots, punts, millor, b, r);
                return;
            }
        }
        if (l.length() > 0 && !jaHiEs(mots.subList(a, b), l.toString())) r.add(l.toString());
    }

    /**
     * [CA] Cert si el vers no ha de tornar a sortir: tot ell és d'un tros ja cantat, o ho és
     * en part (la resta és d'una altra casella) i diu el mateix que un que ja hi és. Un vers
     * que a la partitura està escrit dues vegades surt dues vegades.
     * [EN] True when the line must not appear again: a repeated passage, wholly or in part
     * (the rest being another ending) with the same words as an earlier line.
     */
    private boolean jaHiEs(List<Mot> vers, String text) {
        int rep = 0, totes = 0;
        for (Mot m : vers) { rep += m.repetides; totes += m.totes; }
        boolean nou = sortits.add(text.replaceAll("[^\\p{L}]", "").toLowerCase());
        return rep == totes || rep > 0 && !nou;
    }
}
