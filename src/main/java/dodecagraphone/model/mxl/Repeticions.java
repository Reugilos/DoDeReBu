package dodecagraphone.model.mxl;

import dodecagraphone.model.RepeatMarks;
import dodecagraphone.model.component.MyGridScore.ScoreChange;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * [CA] Com es llegeixen les marques de repetició. {@link #compassos} converteix les
 * marques de la graella en compassos amb signes, i {@link #ordre} diu en quin ordre
 * sonen. És l'únic lloc que ho decideix: el fan servir el reproductor, el MIDI
 * desplegat, el MusicXML i el detector de repeticions.
 * <p>
 * Segueix les convencions habituals: després d'un D.C. o un D.S. no es torna a repetir
 * res i només sona l'última casella; un {@code :|} sense {@code |:} torna al començament
 * (o al final de la repetició anterior); un D.S. sense segno no fa res.
 * <p>
 * [EN] The one place that decides how repeat marks are played; used by the player, the
 * unfolded MIDI, MusicXML and the repeat detector.
 */
public final class Repeticions {

    private Repeticions() {}

    /** [CA] Topall de seguretat per a fitxers amb signes impossibles. / [EN] Safety cap. */
    private static final int MAX_COMPASSOS = 20000;

    // ── Desplegar ───────────────────────────────────────────────────────────

    /** [CA] Índexs dels compassos en l'ordre en què sonen. / [EN] Measure indices in playing order. */
    public static List<Integer> ordre(List<Compas> w) {
        List<Integer> r = new ArrayList<>();
        Set<Integer> saltsFets = new HashSet<>();
        int i = 0, pas = 1, inici = 0;
        String salt = null;                  // el salt que s'està fent, o null
        boolean veniaDeCasella = false;
        while (i < w.size() && r.size() < MAX_COMPASSOS) {
            Compas m = w.get(i);
            if (salt == null) {
                if (m.casella.isEmpty() && veniaDeCasella) { pas = 1; inici = i; }
                if (m.iniciRep && inici != i) { inici = i; pas = 1; }
            }
            veniaDeCasella = !m.casella.isEmpty();
            // Després d'un salt no es repeteix res: només sona l'última casella.
            if (veniaDeCasella && !m.casella.contains(salt == null ? pas : passades(w, i))) { i++; continue; }
            r.add(i);
            if (salt != null) {
                if (m.fine && salt.endsWith("fine")) break;
                if (m.aCoda && salt.endsWith("coda")) {
                    int c = i + 1;
                    while (c < w.size() && !w.get(c).coda) c++;
                    if (c < w.size()) { i = c; salt = null; inici = i; pas = 1; veniaDeCasella = false; continue; }
                }
            } else if (m.finalRep > 0) {
                veniaDeCasella = false;
                if (pas < passades(w, i)) { pas++; i = inici; continue; }
                pas = 1; inici = i + 1;
            }
            if (m.salt != null) {
                if (saltsFets.add(i)) {
                    int desti = desti(w, i);
                    if (desti >= 0) { salt = m.salt; i = desti; veniaDeCasella = false; continue; }
                } else if (salt != null) { salt = null; inici = i + 1; pas = 1; }   // ja s'ha tornat fins aquí
            }
            i++;
        }
        return r;
    }

    /** [CA] On porta el salt del compàs {@code i}, o -1. / [EN] Target of the jump, or -1. */
    static int desti(List<Compas> w, int i) {
        if (w.get(i).salt.startsWith("dc")) return 0;
        for (int k = i; k >= 0; k--) if (w.get(k).segno) return k;
        return -1;
    }

    /** [CA] Vegades que sona la repetició que acaba a {@code i}, comptant-hi les caselles del grup. */
    private static int passades(List<Compas> w, int i) {
        int n = w.get(i).finalRep;
        if (w.get(i).casella.isEmpty()) return n;
        int a = i;
        while (a > 0 && !w.get(a - 1).casella.isEmpty() && !iniciaGrup(w.get(a))) a--;
        for (int k = a; k < w.size() && !w.get(k).casella.isEmpty() && (k == a || !iniciaGrup(w.get(k))); k++)
            n = Math.max(n, Math.max(w.get(k).casella.last(), w.get(k).finalRep));
        return n;
    }

    private static boolean iniciaGrup(Compas c) {
        return c.iniciCasella && c.casella.contains(1);
    }

    // ── Seccions: per saber quines estrofes hi ha ────────────────────────────

    /**
     * [CA] Per a cada compàs, el número de la seva secció: compassos seguits que
     * sonen sempre plegats. És el que decideix quina estrofa toca a cada passada.
     * [EN] For each measure, its section: consecutive measures that always play together.
     */
    public static int[] seccions(int n, List<Integer> ordre) {
        List<List<Integer>> quan = new ArrayList<>();
        for (int i = 0; i < n; i++) quan.add(new ArrayList<>());
        for (int k = 0; k < ordre.size(); k++) quan.get(ordre.get(k)).add(k);
        int[] s = new int[n];
        for (int i = 1; i < n; i++) {
            List<Integer> a = quan.get(i - 1), b = quan.get(i);
            boolean igual = a.size() == b.size();
            for (int k = 0; igual && k < a.size(); k++) igual = a.get(k) + 1 == b.get(k);
            s[i] = igual ? s[i - 1] : s[i - 1] + 1;
        }
        return s;
    }

    /**
     * [CA] L'estrofa que se sent a la passada {@code k} si a la secció hi ha escrites
     * {@code escrites}: la seva, si no l'última d'abans, i si no la primera que hi hagi.
     * [EN] The verse heard on pass {@code k} given the written ones.
     */
    public static int estrofa(int k, TreeSet<Integer> escrites) {
        Integer v = escrites.floor(k);
        return v != null ? v : escrites.isEmpty() ? 0 : escrites.first();
    }

    // ── Dels signes als compassos ───────────────────────────────────────────

    /** [CA] Cert si hi ha cap marca de repetició. / [EN] True if there is any repeat mark. */
    public static boolean nHiHa(Map<Integer, ScoreChange> canvis) {
        for (ScoreChange c : canvis.values()) if (!c.repeats.isEmpty()) return true;
        return false;
    }

    /**
     * [CA] Talla la música entre {@code ini} i {@code fi} per les barres i per les marques, i
     * reparteix les marques entre els compassos que obren i els que tanquen.
     * [EN] Cuts the music at barlines and marks, and gives each mark to its measure.
     */
    public static List<Compas> compassos(Map<Integer, ScoreChange> canvis, Collection<Integer> barres, int ini, int fi) {
        TreeMap<Integer, TreeSet<String>> m = new TreeMap<>();
        for (Map.Entry<Integer, ScoreChange> e : canvis.entrySet())
            if (!e.getValue().repeats.isEmpty())
                m.computeIfAbsent(Math.max(ini, Math.min(fi, e.getKey())), k -> RepeatMarks.newSet()).addAll(e.getValue().repeats);
        TreeSet<Integer> talls = new TreeSet<>(m.keySet());
        for (Integer b : barres) if (b > ini && b < fi) talls.add(b);
        talls.add(ini);
        talls.add(fi);
        List<Compas> w = new ArrayList<>();
        Integer a = null;
        for (Integer b : talls) {
            if (a != null) {
                Compas c = new Compas();
                c.inici = a;
                c.len = b - a;
                for (String t : m.getOrDefault(a, RepeatMarks.newSet())) {
                    if (t.equals(RepeatMarks.START)) c.iniciRep = true;
                    else if (t.equals(RepeatMarks.SEGNO)) c.segno = true;
                    else if (t.equals(RepeatMarks.CODA)) c.coda = true;
                    else if (RepeatMarks.endingNumber(t) > 0) { c.iniciCasella = true; c.casella.add(RepeatMarks.endingNumber(t)); }
                }
                for (String t : m.getOrDefault(b, RepeatMarks.newSet())) {
                    if (RepeatMarks.times(t) > 0) c.finalRep = RepeatMarks.times(t);
                    else if (t.equals(RepeatMarks.TO_CODA)) c.aCoda = true;
                    else if (t.equals(RepeatMarks.FINE)) c.fine = true;
                    else if (t.equals(RepeatMarks.ENDING_STOP)) c.fiCasella = true;
                    else if (RepeatMarks.isJump(t)) c.salt = t;
                }
                w.add(c);
            }
            a = b;
        }
        // Fins on arriba cada casella: fins que alguna cosa la tanca i, si no res, un compàs.
        for (int i = 0; i < w.size(); i++) {
            Compas c = w.get(i);
            if (!c.iniciCasella) { if (c.casella.isEmpty()) c.fiCasella = false; continue; }
            int j = i;
            while (j < w.size() && !(w.get(j).finalRep > 0 || w.get(j).fiCasella || w.get(j).salt != null)) {
                j++;
                if (j < w.size() && (w.get(j).iniciCasella || w.get(j).iniciRep)) j = w.size();
            }
            if (j >= w.size()) j = i;
            for (int k = i; k <= j; k++) {
                w.get(k).casella.addAll(c.casella);
                w.get(k).fiCasella = k == j;
            }
        }
        return w;
    }

    /**
     * [CA] Les columnes en l'ordre en què han de sonar: el que segueix el reproductor.
     * [EN] The columns in playing order, for the player.
     */
    public static int[] recorregut(List<Compas> w) {
        List<Integer> o = ordre(w);
        int n = 0;
        for (Integer i : o) n += w.get(i).len;
        int[] r = new int[n];
        n = 0;
        for (Integer i : o) for (int c = w.get(i).inici; c < w.get(i).fi(); c++) r[n++] = c;
        return r;
    }
}
