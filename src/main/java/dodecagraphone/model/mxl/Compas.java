package dodecagraphone.model.mxl;

import java.util.TreeSet;

/**
 * [CA] Un compàs de la partitura, o un tros si hi ha una marca a dins, amb els seus
 * signes de repetició. / [EN] A measure (or a part of one, if a mark falls inside) and its repeat signs.
 */
public final class Compas {
    public int inici;
    /** [CA] Durada en columnes. / [EN] Length in columns. */
    public int len;
    boolean iniciRep;
    /** [CA] Vegades que sona la repetició que acaba aquí; 0 si no n'acaba cap. / [EN] Total passes, or 0. */
    int finalRep;
    /** [CA] Passades de la casella on és; buit si no és en cap. / [EN] Passes of its ending. */
    final TreeSet<Integer> casella = new TreeSet<>();
    boolean iniciCasella, fiCasella;
    boolean segno, coda, aCoda, fine;
    /** [CA] El salt (D.C./D.S.) que hi ha al final, o null. / [EN] The jump at its end, or null. */
    String salt;

    public int fi() { return inici + len; }
}
