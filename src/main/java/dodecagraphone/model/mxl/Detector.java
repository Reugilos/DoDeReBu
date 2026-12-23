package dodecagraphone.model.mxl;

import dodecagraphone.model.RepeatMarks;
import dodecagraphone.model.component.MyGridScore.ScoreChange;
import dodecagraphone.model.mxl.Partitura.Nota;
import dodecagraphone.model.mxl.Partitura.Pista;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * [CA] Busca repeticions en una partitura escrita de seguida i diu com plegar-la:
 * quins trossos sobren i quines marques calen. Compara compassos sencers (notes, acords
 * i el que hi ha vigent; la lletra no, que passa a ser una altra estrofa) i tria la manera
 * que deixa menys compassos escrits, amb repeticions senceres, caselles i, si val la pena,
 * un D.C. o D.S. El resultat es <b>comprova</b> tornant-lo a desplegar.
 * <p>
 * [EN] Finds repeats in a score written out in full and tells how to fold it: which
 * parts are redundant and which marks are needed. The result is checked by unfolding it.
 */
public final class Detector {

    /** [CA] Com es plega. Les columnes de les marques i de la lletra són les de després. / [EN] The folding. */
    public static final class Plec {
        /** [CA] Trossos que sobren, {columna, quantes}, del final cap al principi. / [EN] Redundant ranges, last first. */
        public final List<int[]> sobren = new ArrayList<>();
        public final TreeMap<Integer, TreeSet<String>> marques = new TreeMap<>();
        /** [CA] Pista → estrofa → columna → síl·laba, de la segona estrofa en amunt. / [EN] Lyrics of verse 2 and up. */
        public final TreeMap<Integer, TreeMap<Integer, TreeMap<Integer, String>>> lletra = new TreeMap<>();
        /**
         * [CA] Títols proposats per a les parts, per columna: A, B, C…; A1 si s'assembla molt a
         * A, i {@link #INTRO} per al començament que no es canta. Buit si la partitura ja en té.
         * [EN] Suggested section titles, by column; empty when the score already has some.
         */
        public final TreeMap<Integer, String> titols = new TreeMap<>();
        public int compassosAbans, compassosDespres;
    }

    /** [CA] Marca de «introducció» a {@link Plec#titols}: el text el posa la interfície. / [EN] Stands for "intro". */
    public static final String INTRO = "\0intro";
    /** [CA] Compassos escrits que ha de tenir un tros per ser una part, i una introducció: un
     *  compàs que fa voltes no és cap part. / [EN] Shortest section and intro, in written measures. */
    private static final int MIN_PART = 4, MIN_INTRO = 2;

    /** [CA] Compassos que ha d'estalviar un salt perquè valgui la pena. / [EN] Measures a jump must save. */
    private static final int ESTALVI_SALT = 4;
    /** [CA] Compassos que ha d'estalviar una repetició. / [EN] Measures a repeat must save. */
    private static final int ESTALVI_REPETICIO = 2;

    private final Partitura p;
    private final List<Compas> ms;
    private final int n;
    private int[] sig;
    private boolean[] talla;
    private int[][] iguals;

    private Detector(Partitura p) {
        this.p = p;
        this.ms = p.compassos();
        this.n = ms.size();
    }

    /** [CA] El millor plec, o null si no hi ha res per plegar. / [EN] The best folding, or null. */
    public static Plec busca(Partitura p) {
        if (Repeticions.nHiHa(p.canvis) || p.fiContingut() == 0) return null;
        return new Detector(p).busca();
    }

    /** [CA] Un pas de la solució: compassos solts, o una repetició. */
    private static final class Pas {
        int de, a;                  // compassos que cobreix
        int cos, casella, vegades;  // vegades = 0: un compàs solt; casella = llargada de la 1a casella
        int fins2;                  // compassos de l'última casella
    }

    private Plec busca() {
        empremtes();
        double[] davant = new double[n + 1], darrere = new double[n + 1];
        Pas[] arriba = new Pas[n + 1], surt = new Pas[n + 1];
        java.util.Arrays.fill(davant, 1e9);
        java.util.Arrays.fill(darrere, 1e9);
        davant[0] = 0;
        darrere[n] = 0;
        List<List<Pas>> passos = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            passos.add(passos(i));
            for (Pas s : passos.get(i)) {
                double c = davant[i] + cost(s);
                if (c < davant[s.a] - 1e-9) { davant[s.a] = c; arriba[s.a] = s; }
            }
        }
        for (int i = n - 1; i >= 0; i--) for (Pas s : passos.get(i)) {
            double c = darrere[s.a] + cost(s);
            if (c < darrere[i] - 1e-9) { darrere[i] = c; surt[i] = s; }
        }

        // Amb un salt: [0, j) plegat, D.C. o D.S. a j, R compassos ja escrits i, si cal, la coda.
        double millor = davant[n] - ESTALVI_SALT + 1.5;      // el salt mateix en costa 1
        int mj = -1, mt = -1, mr = 0;
        for (int j = 1; j < n; j++) {
            if (!talla[j]) continue;
            List<Integer> w = new ArrayList<>();
            for (Pas s : cami(arriba, j)) tornada(s, w);
            for (int t = 0; t < w.size(); t++) {
                if (!talla[w.get(t)]) continue;
                int r = 0;
                while (t + r < w.size() && j + r < n && sig[w.get(t + r)] == sig[j + r]) {
                    r++;
                    boolean fi = j + r == n;
                    if (r < ESTALVI_SALT || !(fi || (talla[j + r] && talla[w.get(t + r - 1) + 1]))) continue;
                    if (!fi && t + r == w.size()) continue;       // sense res al mig és una repetició
                    if (t == 0 && t + r == w.size()) continue;
                    double c = davant[j] + 1 + darrere[j + r];
                    if (c < millor - 1e-9) { millor = c; mj = j; mt = t; mr = r; }
                }
            }
        }
        if (mj >= 0) {
            Plec pl = plec(cami(arriba, mj), mj, mt, mr, surt);
            if (pl != null) return pl;
        }
        return plec(cami(arriba, n), n, 0, 0, surt);
    }

    private static double cost(Pas s) {
        return s.vegades == 0 ? 1 : s.cos + s.casella + s.fins2 + (s.casella > 0 ? 0.6 : 0.5);
    }

    private static List<Pas> cami(Pas[] arriba, int fins) {
        List<Pas> r = new ArrayList<>();
        for (int i = fins; i > 0; i = arriba[i].de) r.add(arriba[i]);
        Collections.reverse(r);
        return r;
    }

    /** [CA] Els compassos d'un pas que sonen en tornar d'un salt: un cop, amb l'última casella. */
    private static void tornada(Pas s, List<Integer> w) {
        if (s.vegades == 0) { w.add(s.de); return; }
        for (int k = 0; k < s.cos; k++) w.add(s.de + k);
        for (int k = s.a - s.fins2; k < s.a; k++) w.add(k);
    }

    private List<Pas> passos(int i) {
        List<Pas> r = new ArrayList<>();
        Pas u = new Pas();
        u.de = i; u.a = i + 1;
        r.add(u);
        if (!talla[i]) return r;
        for (int l = 1; i + 2 * l <= n; l++) {
            if (!talla[i + l] || iguals[i][i + l] < 1) continue;
            // Repetició sencera
            int v = 1 + iguals[i][i + l] / l;
            for (int t = v; t >= 2; t--) {
                if (l * (t - 1) < ESTALVI_REPETICIO || !talla[i + t * l]) continue;
                Pas s = new Pas();
                s.de = i; s.a = i + t * l; s.cos = l; s.vegades = t;
                r.add(s);
            }
            // Amb caselles: (cos + casella) sona t-1 vegades, i després cos + una altra casella
            for (int t = v + 1; t >= 2; t--) {
                int ultim = i + (t - 1) * l;
                int comu = Math.min(l - 1, iguals[i][ultim]);
                for (int cos = comu; cos >= 1 && l - cos <= Math.max(2, cos); cos--) {
                    int e2 = ultim + cos, cas = l - cos;
                    if (cos * (t - 1) < ESTALVI_REPETICIO || e2 >= n || !talla[i + cos] || !talla[e2]) continue;
                    if (sig[i + cos] == sig[e2] && cas > 1) continue;     // la casella pot començar més tard
                    int fins2 = Math.min(cas, n - e2);
                    if (!talla[e2 + fins2]) continue;
                    Pas s = new Pas();
                    s.de = i; s.a = e2 + fins2; s.cos = cos; s.casella = cas; s.vegades = t; s.fins2 = fins2;
                    r.add(s);
                }
            }
        }
        return r;
    }

    // ── Comparar compassos ──────────────────────────────────────────────────

    private void empremtes() {
        List<StringBuilder> t = new ArrayList<>();
        talla = new boolean[n + 1];
        java.util.Arrays.fill(talla, true);
        for (Compas c : ms) {
            t.add(new StringBuilder("" + c.len));
            ScoreChange v = p.vigent(c.inici);
            v.measurePhase = null; v.colInBeatPhase = null;
            t.get(t.size() - 1).append(v.toMeta(0));
            for (Map.Entry<Integer, ScoreChange> e : p.canvis.subMap(c.inici, false, c.fi(), false).entrySet())
            {
                ScoreChange x = e.getValue().copy();
                x.part = null;                       // un títol no fa diferent la música
                t.get(t.size() - 1).append(x.toMeta(e.getKey() - c.inici));
            }
            Map.Entry<Integer, String> a = p.acords.floorEntry(c.inici);
            t.get(t.size() - 1).append("|A").append(a == null ? "" : a.getValue());
            for (Map.Entry<Integer, String> e : p.acords.subMap(c.inici, false, c.fi(), false).entrySet())
                t.get(t.size() - 1).append(e.getKey() - c.inici).append(e.getValue()).append(';');
        }
        for (Pista q : p.pistes) {
            if (q.esAcords()) continue;
            List<Nota> ns = new ArrayList<>(q.notes);
            ns.sort(java.util.Comparator.comparingInt((Nota x) -> x.col).thenComparingInt(x -> x.pitch));
            int i = 0;
            for (Nota x : ns) {
                while (i < n - 1 && ms.get(i).fi() <= x.col) i++;
                Compas c = ms.get(i);
                t.get(i).append("|").append(q.id).append(':').append(x.col - c.inici).append('+').append(x.len)
                        .append(':').append(x.pitch).append('/').append(x.vel);
                for (int k = i + 1; k < n && ms.get(k).inici < x.fi(); k++) talla[k] = false;
            }
        }
        sig = new int[n];
        Map<String, Integer> ids = new HashMap<>();
        for (int i = 0; i < n; i++) sig[i] = ids.computeIfAbsent(t.get(i).toString(), k -> ids.size());
        iguals = new int[n + 1][n + 1];
        for (int i = n - 1; i >= 0; i--) for (int j = n - 1; j >= 0; j--) iguals[i][j] = sig[i] == sig[j] ? iguals[i + 1][j + 1] + 1 : 0;
    }

    // ── Construir el plec ───────────────────────────────────────────────────

    private Plec plec(List<Pas> abans, int salt, int desti, int tornats, Pas[] surt) {
        List<Integer> escrits = new ArrayList<>();       // compassos que queden, per ordre
        TreeMap<Integer, TreeSet<String>> m = new TreeMap<>();   // marques, per posició a la llista
        List<Integer> tornada = new ArrayList<>();
        for (Pas s : abans) {
            int base = escrits.size();
            tornada(s, tornada);
            posa(s, escrits, m);
            if (base == escrits.size()) return null;
        }
        if (salt < n) {
            boolean fi = salt + tornats == n;
            int primer = escrits.indexOf(tornada.get(desti)), ultim = escrits.indexOf(tornada.get(desti + tornats - 1));
            boolean sencer = fi && desti + tornats == tornada.size();
            String tipus = desti == 0 ? "dc" : "ds";
            if (desti > 0) marca(m, primer, RepeatMarks.SEGNO);
            if (!sencer) marca(m, ultim + 1, fi ? RepeatMarks.FINE : RepeatMarks.TO_CODA);
            marca(m, escrits.size(), tipus + (sencer ? "" : fi ? "fine" : "coda"));
            if (!fi) marca(m, escrits.size(), RepeatMarks.CODA);
            for (int i = salt + tornats; i < n; i = surt[i].a) posa(surt[i], escrits, m);
        }
        if (escrits.size() == n) return null;

        Plec r = new Plec();
        r.compassosAbans = n;
        r.compassosDespres = escrits.size();
        int[] nova = new int[escrits.size() + 1];
        nova[0] = ms.get(0).inici;
        for (int i = 0; i < escrits.size(); i++) nova[i + 1] = nova[i] + ms.get(escrits.get(i)).len;
        for (Map.Entry<Integer, TreeSet<String>> e : m.entrySet()) r.marques.put(e.getKey() == 0 ? 0 : nova[e.getKey()], e.getValue());
        for (int i = n - 1; i >= 0; i--) if (!escrits.contains(i)) {
            int[] u = r.sobren.isEmpty() ? null : r.sobren.get(r.sobren.size() - 1);
            if (u != null && u[0] == ms.get(i).fi()) { u[0] = ms.get(i).inici; u[1] += ms.get(i).len; }
            else r.sobren.add(new int[]{ms.get(i).inici, ms.get(i).len});
        }
        if (!comprova(r, escrits, nova)) return null;
        titols(r, escrits, nova, m);
        return r;
    }

    private void posa(Pas s, List<Integer> escrits, TreeMap<Integer, TreeSet<String>> m) {
        if (s.vegades == 0) { escrits.add(s.de); return; }
        marca(m, escrits.size(), RepeatMarks.START);
        for (int k = 0; k < s.cos; k++) escrits.add(s.de + k);
        if (s.casella > 0) for (int v = 1; v < s.vegades; v++) marca(m, escrits.size(), RepeatMarks.ENDING + v);
        for (int k = 0; k < s.casella; k++) escrits.add(s.de + s.cos + k);
        marca(m, escrits.size(), RepeatMarks.back(s.vegades));
        if (s.casella > 0) {
            marca(m, escrits.size(), RepeatMarks.ENDING + s.vegades);
            for (int k = s.a - s.fins2; k < s.a; k++) escrits.add(k);
            marca(m, escrits.size(), RepeatMarks.ENDING_STOP);
        }
    }

    // ── Títols de les parts ─────────────────────────────────────────────────

    /** [CA] Un tros de la partitura plegada, en compassos escrits. */
    private static final class Part {
        final int a, b;
        String nom;
        Part(int a, int b) { this.a = a; this.b = b; }
        boolean curta() { return b - a < MIN_PART; }
    }

    /**
     * [CA] Proposa un títol per a cada part. Les parts surten de les marques (cada repetició
     * n'és una, i el que hi ha entremig) i, dins del que no es repeteix, d'on torna a
     * començar una música que ja ha sortit. La coda no en porta: ja té el seu signe.
     * [EN] Suggests a title for each section: each repeat, what lies between them and, inside
     * it, wherever earlier music comes back. The coda gets none.
     */
    private void titols(Plec r, List<Integer> escrits, int[] nova, TreeMap<Integer, TreeSet<String>> m) {
        for (ScoreChange x : p.canvis.values()) if (x.part != null) return;
        int k = escrits.size(), coda = k;
        int[] s = new int[k];
        for (int i = 0; i < k; i++) s[i] = sig[escrits.get(i)];
        TreeMap<Integer, Integer> talls = new TreeMap<>();       // on comença un tros → vegades que sona
        talls.put(0, 1);
        int obert = 0;
        for (Map.Entry<Integer, TreeSet<String>> e : m.entrySet()) {
            int i = e.getKey();
            boolean casella = false;
            for (String t : e.getValue()) casella |= RepeatMarks.endingNumber(t) > 0;
            for (String t : e.getValue()) {
                if (t.equals(RepeatMarks.CODA)) coda = Math.min(coda, i);
                if (RepeatMarks.times(t) > 0) {
                    talls.put(obert, RepeatMarks.times(t));
                    if (!casella) talls.putIfAbsent(i, 1);
                }
                if (t.equals(RepeatMarks.ENDING_STOP) || t.equals(RepeatMarks.CODA)) talls.putIfAbsent(i, 1);
            }
            for (String t : e.getValue()) if (t.equals(RepeatMarks.START)) { obert = i; talls.put(i, 1); }
        }
        List<Part> parts = new ArrayList<>();
        int cant = primerCantat(escrits);
        for (Map.Entry<Integer, Integer> e : talls.entrySet()) {
            int a = e.getKey(), v = e.getValue();
            Integer b = talls.higherKey(a);
            if (b == null) b = k;
            if (a >= Math.min(b, coda)) continue;
            if (a == 0 && cant >= (v > 1 ? b : MIN_INTRO) && cant < k) {     // el començament no es canta
                Part intro = new Part(0, Math.min(b, cant));
                intro.nom = INTRO;
                parts.add(intro);
                a = intro.b;
                if (a >= b) continue;
            }
            for (int i = a + MIN_PART; v == 1 && i + MIN_PART <= b; i++) {
                for (Part q : parts) if (!INTRO.equals(q.nom) && !q.curta() && s[q.a] == s[i]
                        && semblanca(s, q, new Part(i, Math.min(b, i + q.b - q.a))) >= 0.5) {
                    parts.add(new Part(a, i));
                    a = i;
                    break;
                }
            }
            parts.add(new Part(a, b));
        }
        parts.removeIf(q -> q.nom == null && q.curta());
        if (parts.size() < 2) return;            // una sola part no cal anomenar-la
        char lletra = 'A';
        Map<String, Integer> variants = new HashMap<>();
        for (int i = 0; i < parts.size(); i++) {
            Part q = parts.get(i), millor = null;
            double mes = 0.5 - 1e-9;
            for (int j = 0; j < i && q.nom == null; j++) {
                double x = parts.get(j).nom == null || INTRO.equals(parts.get(j).nom) ? 0 : semblanca(s, parts.get(j), q);
                if (x > mes) { mes = x; millor = parts.get(j); }
            }
            if (q.nom == null && millor != null)
                q.nom = mes > 1 - 1e-9 ? millor.nom : millor.nom.charAt(0) + "" + variants.merge(millor.nom.substring(0, 1), 1, Integer::sum);
            else if (q.nom == null && lletra <= 'Z') q.nom = "" + lletra++;
            if (q.nom != null) r.titols.put(q.a == 0 ? 0 : nova[q.a], q.nom);
        }
    }

    /** [CA] Part de compassos iguals i al mateix lloc, de 0 a 1. / [EN] Share of equal measures in place. */
    private static double semblanca(int[] s, Part x, Part y) {
        int n = 0;
        for (int i = 0; x.a + i < x.b && y.a + i < y.b; i++) if (s[x.a + i] == s[y.a + i]) n++;
        return (double) n / Math.max(x.b - x.a, y.b - y.a);
    }

    /** [CA] El primer compàs escrit que es canta; una anacrusi compta per al compàs que ve. 0 si no hi ha lletra. */
    private int primerCantat(List<Integer> escrits) {
        int primera = Integer.MAX_VALUE;
        for (Pista t : p.pistes) if (!t.lletra(1).isEmpty()) primera = Math.min(primera, t.lletra(1).firstKey());
        if (primera == Integer.MAX_VALUE) return 0;
        for (int i = 0; i < escrits.size(); i++) {
            Compas c = ms.get(escrits.get(i));
            if (primera < c.fi()) return primera < c.inici + c.len / 2 ? i : i + 1;
        }
        return 0;
    }

    private static void marca(TreeMap<Integer, TreeSet<String>> m, int pos, String t) {
        m.computeIfAbsent(pos, k -> RepeatMarks.newSet()).add(t);
    }

    /** [CA] Desplega el plec i mira que soni igual; de passada, reparteix la lletra en estrofes. */
    private boolean comprova(Plec r, List<Integer> escrits, int[] nova) {
        TreeMap<Integer, ScoreChange> canvis = new TreeMap<>();
        r.marques.forEach((c, s) -> { ScoreChange x = new ScoreChange(); x.repeats.addAll(s); canvis.put(c, x); });
        List<Integer> barres = new ArrayList<>();
        for (int c : nova) barres.add(c);
        List<Compas> w = Repeticions.compassos(canvis, barres, nova[0], nova[nova.length - 1]);
        List<Integer> ordre = Repeticions.ordre(w);
        if (w.size() != escrits.size() || ordre.size() != n) return false;
        for (int k = 0; k < n; k++) if (sig[escrits.get(ordre.get(k))] != sig[k]) return false;

        int[] sec = Repeticions.seccions(w.size(), ordre);
        for (Pista t : p.pistes) {
            TreeMap<Integer, String> l = t.lletra(1);
            if (l.isEmpty()) continue;
            int[] vegada = new int[w.size()];
            for (int k = 0; k < n; ) {
                int j = k;
                while (j + 1 < n && ordre.get(j + 1) == ordre.get(j) + 1 && sec[ordre.get(j + 1)] == sec[ordre.get(k)]) j++;
                int i = ordre.get(k), v = ++vegada[i];
                for (int x = k + 1; x <= j; x++) vegada[ordre.get(x)]++;
                if (v > 1) {
                    TreeMap<Integer, String> ara = relatiu(l, ms.get(k).inici, ms.get(j).fi());
                    int anterior = v - 1;
                    TreeMap<Integer, String> abans = null;
                    TreeMap<Integer, TreeMap<Integer, String>> es = r.lletra.computeIfAbsent(t.id, z -> new TreeMap<>());
                    for (; anterior > 1 && abans == null; anterior--) {
                        TreeMap<Integer, String> x = es.get(anterior);
                        if (x != null && !x.subMap(nova[i], true, nova[ordre.get(j) + 1], false).isEmpty())
                            abans = relatiu(x, nova[i], nova[ordre.get(j) + 1]);
                    }
                    if (abans == null) abans = relatiu(l, ms.get(escrits.get(i)).inici, ms.get(escrits.get(ordre.get(j))).fi());
                    if (!ara.equals(abans)) for (Map.Entry<Integer, String> e : ara.entrySet())
                        es.computeIfAbsent(v, z -> new TreeMap<>()).put(nova[i] + e.getKey(), e.getValue());
                }
                k = j + 1;
            }
        }
        return true;
    }

    private static TreeMap<Integer, String> relatiu(TreeMap<Integer, String> m, int a, int b) {
        TreeMap<Integer, String> r = new TreeMap<>();
        for (Map.Entry<Integer, String> e : m.subMap(a, true, b, false).entrySet()) r.put(e.getKey() - a, e.getValue());
        return r;
    }
}
