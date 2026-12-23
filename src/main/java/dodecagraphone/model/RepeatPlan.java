package dodecagraphone.model;

import dodecagraphone.model.component.MyGridScore.ScoreChange;
import dodecagraphone.model.mxl.Compas;
import dodecagraphone.model.mxl.Repeticions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * [CA] El camí que segueix la reproducció quan hi ha marques de repetició: quines columnes
 * sonen, en quin ordre, i a quina volta de cada compàs som. La partitura no canvia: es queda
 * plegada, i el reproductor i la franja de lletra pregunten aquí on toca anar.
 * <p>
 * [EN] The path playback follows when there are repeat marks: which columns sound, in which
 * order, and which pass of each measure we are in. The score itself stays folded.
 */
public final class RepeatPlan {

    private final List<Compas> compassos;
    private final int[] seccio;
    private final int[] ruta;
    private final int[] volta;
    private final List<Integer> ordre;

    private RepeatPlan(List<Compas> compassos) {
        this.compassos = compassos;
        this.ordre = Repeticions.ordre(compassos);
        this.seccio = Repeticions.seccions(compassos.size(), ordre);
        this.ruta = Repeticions.recorregut(compassos);
        this.volta = new int[ruta.length];
        int[] vistes = new int[compassos.size()];
        int k = 0;
        for (int i : ordre) {
            vistes[i]++;
            for (int c = 0; c < compassos.get(i).len; c++) volta[k++] = vistes[i];
        }
    }

    /**
     * @param canvis [CA] el changeMap de la partitura / [EN] the score's changeMap
     * @param barres [CA] columnes de les barres de compàs / [EN] barline columns
     * @param ini    [CA] primera columna de la música / [EN] first column of the music
     * @param fi     [CA] on acaba (la doble barra) / [EN] where it ends
     * @return [CA] el pla, o {@code null} si no hi ha cap repetició / [EN] the plan, or null without repeats
     */
    public static RepeatPlan de(Map<Integer, ScoreChange> canvis, Collection<Integer> barres, int ini, int fi) {
        if (fi <= ini || !Repeticions.nHiHa(canvis)) return null;
        return new RepeatPlan(Repeticions.compassos(canvis, barres, ini, fi));
    }

    /** [CA] Columnes que sonen en total. / [EN] Total number of columns played. */
    public int llargada() { return ruta.length; }

    public int columna(int pos) { return ruta[pos]; }

    /** [CA] A quina volta del compàs som. / [EN] Which pass of its measure. */
    public int volta(int pos) { return volta[pos]; }

    /**
     * [CA] La posició del camí on sona la columna a la volta demanada o, si no n'hi ha tantes, a
     * l'última; -1 si no hi sona mai.
     * [EN] Position where the column sounds on the given pass (or the last one), or -1.
     */
    public int posicio(int col, int voltaVolguda) {
        int r = -1;
        for (int i = 0; i < ruta.length; i++) {
            if (ruta[i] != col) continue;
            r = i;
            if (volta[i] >= voltaVolguda) break;
        }
        return r;
    }

    /** [CA] Les voltes que fa el compàs que en fa més. / [EN] The largest number of passes. */
    public int voltes() {
        int m = 1;
        for (int v : volta) m = Math.max(m, v);
        return m;
    }

    /** [CA] Un tros de la partitura on tota la lletra és de la mateixa estrofa. / [EN] A one-verse range. */
    public static final class Tros {
        /** [CA] Primera columna i la que ve després de l'última. / [EN] First column and the one after the last. */
        public final int ini, fi;
        /** [CA] L'estrofa que hi sona. / [EN] The verse sung there. */
        public final int estrofa;
        /** [CA] Cert si ve de saltar enrere o endavant. / [EN] True when reached by a jump. */
        public final boolean salt;

        Tros(int ini, int fi, int estrofa, boolean salt) {
            this.ini = ini; this.fi = fi; this.estrofa = estrofa; this.salt = salt;
        }
    }

    /**
     * [CA] Què es canta a cada compàs escrit a la volta {@code v}: l'estrofa d'aquella volta o,
     * si en aquell tros no n'hi ha, la que es repeteix.
     * [EN] What is sung in each written measure on pass {@code v}.
     *
     * @param lletra [CA] estrofa → columnes amb síl·laba / [EN] verse → columns with a syllable
     */
    public List<Tros> escrits(int v, Map<Integer, TreeSet<Integer>> lletra) {
        List<Tros> r = new ArrayList<>();
        for (int i = 0; i < compassos.size(); i++) {
            Compas c = compassos.get(i);
            r.add(new Tros(c.inici, c.fi(), Repeticions.estrofa(v, escrites(seccio[i], lletra)), false));
        }
        return r;
    }

    /** [CA] Què es canta de principi a fi, volta a volta. / [EN] What is sung from start to end. */
    public List<Tros> cantats(Map<Integer, TreeSet<Integer>> lletra) {
        List<Tros> r = new ArrayList<>();
        int[] vistes = new int[compassos.size()];
        int abans = -1;
        for (int i : ordre) {
            Compas c = compassos.get(i);
            r.add(new Tros(c.inici, c.fi(), Repeticions.estrofa(++vistes[i], escrites(seccio[i], lletra)),
                    abans >= 0 && i != abans + 1));
            abans = i;
        }
        return r;
    }

    private TreeSet<Integer> escrites(int sec, Map<Integer, TreeSet<Integer>> lletra) {
        TreeSet<Integer> r = new TreeSet<>();
        for (Map.Entry<Integer, TreeSet<Integer>> e : lletra.entrySet())
            for (int i = 0; i < compassos.size(); i++) {
                Compas c = compassos.get(i);
                if (seccio[i] == sec && !e.getValue().subSet(c.inici, c.fi()).isEmpty()) { r.add(e.getKey()); break; }
            }
        return r;
    }
}
