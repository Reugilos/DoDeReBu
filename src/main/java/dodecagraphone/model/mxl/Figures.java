package dodecagraphone.model.mxl;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * [CA] Reparteix les durades d'una veu en figures escrites: rodones, blanques…
 * amb punts, lligadures i tresets. Tot en unitats de 1/24 de negra, comptades des
 * del començament del compàs.
 * <p>
 * [EN] Splits the durations of a voice into written note values: dots, ties and
 * triplets, in 1/24 quarter units from the start of the measure.
 */
final class Figures {

    private Figures() {}

    /** [CA] Unitats per negra. / [EN] Units per quarter note. */
    static final int NEGRA = 24;

    /** [CA] Un tros de nota o silenci amb figura pròpia. / [EN] A piece with its own note value. */
    static final class Figura {
        int inici, dur;
        String tipus;
        int punts;
        boolean treset, obreTreset, tancaTreset;
        /** [CA] Índex de l'event d'on ve. / [EN] Index of the event it comes from. */
        int event;
        int fi() { return inici + dur; }
    }

    private static final String[] NOMS = {"whole", "half", "quarter", "eighth", "16th", "32nd", "64th"};

    /** [CA] Durades dins d'un treset: rodona, blanca amb punt, blanca… / [EN] Values inside a triplet. */
    private static final int[][] TRESET = {{64, 0, 0}, {48, 1, 1}, {32, 1, 0}, {24, 2, 1}, {16, 2, 0}, {12, 3, 1},
        {8, 3, 0}, {6, 4, 1}, {4, 4, 0}, {3, 5, 1}, {2, 5, 0}, {1, 6, 0}};
    private static final int[][] BINARI = {{144, 0, 1}, {96, 0, 0}, {72, 1, 1}, {48, 1, 0}, {36, 2, 1}, {24, 2, 0},
        {18, 3, 1}, {12, 3, 0}, {9, 4, 1}, {6, 4, 0}, {3, 5, 0}};

    /**
     * @param limits [CA] fronteres dels events, de 0 al final del compàs, ordenades i sense buits /
     *               [EN] event boundaries, from 0 to the end of the measure
     * @param compost [CA] cert en 6/8, 9/8… / [EN] true in compound time
     */
    static List<Figura> reparteix(int[] limits, boolean compost) {
        TreeSet<Integer> l = new TreeSet<>();
        for (int x : limits) l.add(x);
        int fi = limits[limits.length - 1];
        List<int[]> tresets = new ArrayList<>();
        int pos = 0;
        while (pos < fi) {
            int s = 12;
            if (!compost) for (int m : new int[]{96, 48, 24}) if (pos % m == 0 && pos + m <= fi) { s = m; break; }
            s = Math.min(s, fi - pos);
            busca(l, pos, s, tresets);
            pos += s;
        }
        List<Figura> r = new ArrayList<>();
        for (int e = 0; e + 1 < limits.length; e++) {
            int a = limits[e];
            while (a < limits[e + 1]) {
                int b = limits[e + 1];
                int[] t = null;
                for (int[] x : tresets) {
                    if (a >= x[0] && a < x[0] + x[1]) { t = x; b = Math.min(b, x[0] + x[1]); break; }
                    if (x[0] > a && x[0] < b) { b = x[0]; break; }
                }
                a = t != null ? treset(a, b, e, t, r) : binari(a, b, e, compost, r);
            }
        }
        return r;
    }

    private static void busca(TreeSet<Integer> l, int a, int s, List<int[]> r) {
        boolean binari = true;
        for (int x : l.subSet(a, false, a + s, false)) if ((x - a) % 3 != 0) binari = false;
        if (binari) return;
        if (s == 96 || s == 48) {
            boolean ample = !l.contains(a + s / 2);
            for (int x : l.subSet(a, false, a + s, false)) if ((x - a) % (s == 96 ? 32 : 8) != 0) ample = false;
            if (!ample) { busca(l, a, s / 2, r); busca(l, a + s / 2, s / 2, r); return; }
        } else if (s == 24 && l.contains(a + 12)) {
            busca(l, a, 12, r); busca(l, a + 12, 12, r); return;
        }
        r.add(new int[]{a, s});
    }

    private static int treset(int a, int b, int e, int[] t, List<Figura> r) {
        while (a < b) {
            for (int[] v : TRESET) if (v[0] <= b - a) {
                Figura f = nova(a, v, e, r);
                f.treset = true;
                f.obreTreset = a == t[0];
                f.tancaTreset = f.fi() == t[0] + t[1];
                a = f.fi();
                break;
            }
        }
        return b;
    }

    private static int binari(int a, int b, int e, boolean compost, List<Figura> r) {
        while (a < b) {
            Figura f = null;
            for (int[] v : BINARI) {
                int base = v[2] == 1 ? v[0] * 2 / 3 : v[0];
                int pas = compost && v[0] % 36 == 0 ? 36 : base >= 48 ? 24 : Math.max(3, base / 2);
                if (v[0] > b - a || a % pas != 0) continue;
                if (compost && v[0] % 36 != 0 && a / 36 != (a + v[0] - 1) / 36) continue;
                f = nova(a, v, e, r);
                break;
            }
            if (f == null) {                 // un tros que no quadra amb cap figura (compassos tallats)
                f = nova(a, new int[]{b - a, 6, 0}, e, r);
            }
            a = f.fi();
        }
        return b;
    }

    private static Figura nova(int a, int[] v, int e, List<Figura> r) {
        Figura f = new Figura();
        f.inici = a; f.dur = v[0]; f.tipus = NOMS[v[1]]; f.punts = v[2]; f.event = e;
        r.add(f);
        return f;
    }
}
