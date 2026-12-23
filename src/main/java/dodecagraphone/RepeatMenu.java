package dodecagraphone;

import dodecagraphone.model.RepeatMarks;
import dodecagraphone.model.RepeatPlan;
import dodecagraphone.model.VerseText;
import dodecagraphone.model.component.MyGridScore;
import dodecagraphone.model.component.MyLyrics;
import dodecagraphone.model.mixer.MyMixer;
import dodecagraphone.model.mixer.MyTrack;
import dodecagraphone.model.mxl.Detector;
import dodecagraphone.model.mxl.Partitura;
import dodecagraphone.model.mxl.Repeticions;
import dodecagraphone.teclesControl.FoldEvent;
import dodecagraphone.ui.DrawKit;
import dodecagraphone.ui.I18n;
import dodecagraphone.ui.MultiOptionDialog;
import dodecagraphone.ui.MyDialogs;
import dodecagraphone.ui.Settings;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;

/**
 * [CA] Les dues finestres de les repeticions: el del botó de marques (posar-ne una o buscar-les
 * totes) i el del botó de la caixa de la lletra (triar la volta o l'estrofa i veure la
 * lletra sencera en vers).
 * <p>
 * [EN] The two repeat windows: the marks button (place one, or detect them all) and the
 * lyrics box button (choose the pass or verse, or read the whole lyrics as verse).
 *
 * @author Claude IA
 * @version 5.0
 */
final class RepeatMenu {

    private RepeatMenu() {}

    /** [CA] Les marques de la finestra, per grups. / [EN] The window's marks, by group. */
    private static final String[] TROSSOS = {
        RepeatMarks.START, RepeatMarks.BACK, RepeatMarks.ENDING, RepeatMarks.ENDING_STOP};
    private static final String[] SALTS = {
        RepeatMarks.SEGNO, RepeatMarks.CODA, RepeatMarks.TO_CODA, RepeatMarks.FINE,
        RepeatMarks.DC, RepeatMarks.DC_FINE, RepeatMarks.DC_CODA,
        RepeatMarks.DS, RepeatMarks.DS_FINE, RepeatMarks.DS_CODA};
    /** [CA] Les opcions que no són cap marca ni cap estrofa. / [EN] Options that are no mark nor verse. */
    private static final String DETECTA = "detecta", VERS = "vers", PART = "part";

    /** [CA] Nom d'una marca per a l'usuari. / [EN] Name of a mark for the user. */
    static String nom(String marca) {
        if (RepeatMarks.times(marca) > 2) return I18n.f("repeat.name.backN", String.valueOf(RepeatMarks.times(marca)));
        if (RepeatMarks.endingNumber(marca) > 0) return I18n.f("repeat.name.endingN", String.valueOf(RepeatMarks.endingNumber(marca)));
        return I18n.t("repeat.name." + marca);
    }

    // ── El botó de marques ───────────────────────────────────────────────────

    /**
     * [CA] La finestra del botó de repeticions, com la del compàs: es tria una marca, que
     * queda a punt de col·locar, o la cerca automàtica.
     * [EN] The repeat button's window, like the time signature one: choose a mark, which is
     * then ready to be placed, or the automatic search.
     */
    static void marques(MyController c) {
        Object tria = MultiOptionDialog.showSingleChoice(c.getUi(), I18n.t("repeat.title"), RepeatMarks.START,
                new MultiOptionDialog.GroupSpec<>("part", I18n.t("part.group"),
                        List.of(new MultiOptionDialog.Choice<>(I18n.t("part.option"), PART)), null),
                grup("repeat.group.section", TROSSOS), grup("repeat.group.jumps", SALTS),
                new MultiOptionDialog.GroupSpec<>("auto", I18n.t("repeat.group.auto"),
                        List.of(new MultiOptionDialog.Choice<>(I18n.t("repeat.detect"), DETECTA)), null));
        if (tria == null) return;
        if (tria.equals(DETECTA)) {
            detecta(c);
            return;
        }
        if (tria.equals(PART)) {
            String titol = demanaPart(c, null);
            if (titol != null) c.startPart(titol);
            return;
        }
        String t = concreta(c, (String) tria, null);
        if (t != null) c.startRepeatMark(t);
    }

    private static MultiOptionDialog.GroupSpec<String> grup(String clau, String[] marques) {
        Font f = UIManager.getFont("Label.font").deriveFont(Font.BOLD);
        List<MultiOptionDialog.Choice<String>> l = new ArrayList<>();
        for (String marca : marques) {
            String rotul = RepeatMarks.label(marca.equals(RepeatMarks.ENDING) ? RepeatMarks.ENDING + 1 : marca);
            l.add(new MultiOptionDialog.Choice<>(I18n.t("repeat.name." + marca), marca, DrawKit.iconaDeRepeticio(rotul, f)));
        }
        return new MultiOptionDialog.GroupSpec<>(clau, I18n.t(clau), l, null);
    }

    /**
     * [CA] Demana el títol d'una part: un dels habituals o el que s'escrigui. {@code null} si es
     * cancel·la. / [EN] Asks for a section title: a usual one or free text; {@code null} if cancelled.
     *
     * @param actual [CA] el que té ara, o null si és nova / [EN] the current one, or null
     */
    static String demanaPart(MyController c, String actual) {
        return MyGridScore.ScoreChange.netejaPart(MyDialogs.demanaTriaOText(c.getUi(), I18n.t("part.prompt"),
                I18n.t("part.title"), I18n.t("part.names").split(","), actual != null ? actual : lletraLliure(c)));
    }

    /** [CA] La primera lletra que encara no és el títol de cap part. / [EN] The first unused letter. */
    private static String lletraLliure(MyController c) {
        Set<String> hiSon = new HashSet<>();
        for (MyGridScore.ScoreChange sc : c.getAllPurposeScore().getChangeMap().values()) if (sc.part != null) hiSon.add(sc.part);
        for (char x = 'A'; x <= 'Z'; x++) if (!hiSon.contains("" + x)) return "" + x;
        return "";
    }

    /** [CA] Un text per posar dins d'un rètol en HTML. / [EN] Text made safe for an HTML label. */
    static String html(String t) {
        return t.replace("&", "&amp;").replace("<", "&lt;");
    }

    /**
     * [CA] Demana el que faltava per saber: quantes vegades sona o quin número de casella
     * és. {@code null} si es cancel·la. / [EN] Asks for the times or the ending number.
     */
    static String concreta(MyController c, String marca, String actual) {
        boolean final_ = RepeatMarks.times(marca) > 0;
        if (!final_ && !marca.equals(RepeatMarks.ENDING) && RepeatMarks.endingNumber(marca) == 0) return marca;
        int defecte = final_ ? 2 : 1;
        if (actual != null) defecte = final_ ? RepeatMarks.times(actual) : RepeatMarks.endingNumber(actual);
        else if (!final_) {
            for (MyGridScore.ScoreChange sc : c.getAllPurposeScore().getChangeMap().values())
                for (String t : sc.repeats) if (RepeatMarks.endingNumber(t) == defecte) defecte++;
        }
        String r = MyDialogs.mostraInputDialog(I18n.t(final_ ? "repeat.times.prompt" : "repeat.ending.prompt"),
                I18n.t("repeat.title"), String.valueOf(defecte));
        if (r == null) return null;
        try {
            int n = Integer.parseInt(r.trim());
            if (n >= (final_ ? 2 : 1) && n <= 99) return final_ ? RepeatMarks.back(n) : RepeatMarks.ENDING + n;
        } catch (NumberFormatException e) {
            // cau a l'avís
        }
        MyDialogs.mostraError(I18n.f("repeat.number.invalid", r), I18n.t("repeat.title"));
        return null;
    }

    // ── El detector ──────────────────────────────────────────────────────────

    /**
     * [CA] Busca música repetida i, si l'usuari hi està d'acord, plega la partitura: treu
     * els compassos que sobren, posa les marques i passa la lletra repetida a estrofes.
     * [EN] Looks for repeated music and, if the user agrees, folds the score.
     */
    static void detecta(MyController c) {
        String titol = I18n.t("repeat.detect.title");
        if (c.getRepeatPlan() != null) {
            MyDialogs.mostraMissatge(I18n.t("repeat.detect.hasMarks"), titol);
            return;
        }
        Detector.Plec p = null;
        try {
            p = busca(c);
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (p == null) {
            MyDialogs.mostraMissatge(I18n.t("repeat.detect.none"), titol);
            return;
        }
        if (MyDialogs.demanaConfirmacio(I18n.f("repeat.detect.confirm",
                String.valueOf(p.compassosAbans), String.valueOf(p.compassosDespres)), titol) != 0) return;
        plega(c, p);
    }

    static Detector.Plec busca(MyController c) throws Exception {
        Set<Integer> totes = new HashSet<>();
        MyMixer mx = c.getMixer();
        for (MyTrack t : mx.getTracks()) if (!t.isDeleted()) totes.add(t.getId());
        if (mx.getDrumsTrack() != null) totes.add(mx.getDrumsTrack().getId());
        Partitura p = Partitura.deSequencia(c.getAllPurposeScore().composeSequence(false, totes), Settings.getnColsQuarter());
        return Detector.busca(p);
    }

    static void plega(MyController c, Detector.Plec p) {
        MyGridScore score = c.getAllPurposeScore();
        MyLyrics ly = c.getMyLyrics();
        if (ly.isEditMode()) ly.exitEditMode();
        int nc = score.getNumCols();
        MyGridScore.State abans = score.saveState(nc);
        Map<Integer, List<MyLyrics.LyricSegment>> lletraAbans = ly.copiaDeTot();
        for (int[] s : p.sobren) c.deleteNColumnsAt(s[0], s[1]);
        for (Map.Entry<Integer, TreeSet<String>> e : p.marques.entrySet()) {
            MyGridScore.ScoreChange sc = score.getChangeMap().get(e.getKey());
            sc = sc == null ? new MyGridScore.ScoreChange() : sc.copy();
            sc.repeats.addAll(e.getValue());
            score.putScoreChange(e.getKey(), sc);
        }
        for (Map.Entry<Integer, String> e : p.titols.entrySet()) {
            MyGridScore.ScoreChange sc = score.getChangeMap().get(e.getKey());
            sc = sc == null ? new MyGridScore.ScoreChange() : sc.copy();
            sc.part = e.getValue().equals(Detector.INTRO) ? I18n.t("part.intro") : e.getValue();
            score.putScoreChange(e.getKey(), sc);
        }
        for (Map.Entry<Integer, TreeMap<Integer, TreeMap<Integer, String>>> t : p.lletra.entrySet())
            for (Map.Entry<Integer, TreeMap<Integer, String>> v : t.getValue().entrySet())
                for (Map.Entry<Integer, String> s : v.getValue().entrySet())
                    ly.setLyric(s.getKey(), MyLyrics.clau(t.getKey(), v.getKey()), s.getValue());
        c.afegirEvent(new FoldEvent(c, abans, lletraAbans, score.saveState(nc), ly.copiaDeTot()));
        c.refreshAfterFold();
    }

    // ── El botó de la lletra ─────────────────────────────────────────────────

    /** [CA] El text del botó: la volta o l'estrofa que es veu. / [EN] The button's text. */
    static String rotulDeLletra(MyController c) {
        // Es crida a cada repintat: només es mira si hi ha marques, sense fer el pla.
        return nomDeVolta(Repeticions.nHiHa(c.getAllPurposeScore().getChangeMap()), c.getMyLyrics().getEstrofa());
    }

    private static String nomDeVolta(boolean voltes, int v) {
        return I18n.f(voltes ? "lyrics.menu.pass" : "lyrics.menu.verse", String.valueOf(v));
    }

    /**
     * [CA] La finestra del botó de la caixa de la lletra: quina volta o estrofa es veu, o
     * la lletra sencera en vers. Només hi surten les que tenen lletra; «Nova estrofa» obre
     * la primera que és buida.
     * [EN] The lyrics box button's window: which pass or verse is shown, or the whole lyrics
     * as verse. Only those with lyrics are listed; "New verse" opens the first empty one.
     */
    static void lletra(MyController c) {
        MyLyrics ly = c.getMyLyrics();
        RepeatPlan pla = c.getRepeatPlan();
        int voltes = pla == null ? 0 : pla.voltes();
        Set<Integer> escrites = ly.columnesPerEstrofa(ly.getDisplayTrackId()).keySet();
        int ara = ly.getEstrofaTriada();
        int nova = 1;
        if (!escrites.contains(ara)) nova = ara;        // s'acaba d'obrir i encara no s'hi ha escrit
        else while (escrites.contains(nova)) nova++;
        List<MultiOptionDialog.Choice<Object>> l = new ArrayList<>();
        for (int v : escrites) l.add(new MultiOptionDialog.Choice<>(nomDeVolta(v <= voltes, v), v));
        l.add(new MultiOptionDialog.Choice<>(I18n.t("lyrics.menu.newVerse"), nova));
        List<MultiOptionDialog.GroupSpec<?>> grups = new ArrayList<>();
        grups.add(new MultiOptionDialog.GroupSpec<>("volta", I18n.t("lyrics.group.shown"), l, null));
        if (!escrites.isEmpty()) grups.add(new MultiOptionDialog.GroupSpec<>("vers", I18n.t("lyrics.group.all"),
                List.of(new MultiOptionDialog.Choice<>(I18n.t("lyrics.menu.fullText"), VERS)), null));
        Object tria = MultiOptionDialog.showSingleChoice(c.getUi(), I18n.t("lyrics.menu.title"), ara,
                grups.toArray(new MultiOptionDialog.GroupSpec<?>[0]));
        if (tria == null) return;
        if (tria.equals(VERS)) {
            mostraVers(c);
            return;
        }
        ly.setEstrofa((Integer) tria);
        c.drawFull(true);
    }

    /**
     * [CA] La lletra sencera en vers, en l'ordre en què es canta: amb marques de
     * repetició, seguint-les; al final, les estrofes que cap volta no canta. Els
     * versos que una altra volta canta igual hi surten un sol cop.
     * [EN] The whole lyrics as verse, in singing order; verses no pass sings go last. Lines
     * another pass sings unchanged appear once.
     */
    static String lletraEnVers(MyController c) {
        MyLyrics ly = c.getMyLyrics();
        if (ly.isEditMode()) ly.exitEditMode();
        int pista = ly.getDisplayTrackId();
        Map<Integer, TreeSet<Integer>> cols = ly.columnesPerEstrofa(pista);
        RepeatPlan pla = c.getRepeatPlan();
        VerseText t = new VerseText();
        Set<Integer> cantades = new HashSet<>();
        Set<Integer> sortits = new HashSet<>();         // compàs i estrofa que ja hi són
        if (pla != null) {
            int temps = 0;
            int abans = 0;
            for (RepeatPlan.Tros tr : pla.cantats(cols)) {
                if (tr.ini < abans) t.salt();           // torna enrere: comença una volta
                abans = tr.ini;
                if (tr.estrofa > 0) {
                    boolean repetida = !sortits.add(MyLyrics.clau(tr.ini, tr.estrofa));
                    cantades.add(tr.estrofa);
                    afegeix(t, ly, pista, tr.estrofa, tr.ini, tr.fi, temps, repetida);
                }
                temps += tr.fi - tr.ini;
            }
            t.estrofa();
        }
        for (Integer v : new TreeSet<>(cols.keySet())) {
            if (cantades.contains(v)) continue;
            afegeix(t, ly, pista, v, 0, Integer.MAX_VALUE, 0, false);
            t.estrofa();
        }
        return t.text();
    }

    private static void afegeix(VerseText t, MyLyrics ly, int pista, int v, int ini, int fi, int temps, boolean repetida) {
        List<MyLyrics.LyricSegment> l = new ArrayList<>(ly.getLyricsByTrack().getOrDefault(MyLyrics.clau(pista, v), List.of()));
        l.sort((a, b) -> Integer.compare(a.col, b.col));
        for (MyLyrics.LyricSegment s : l) if (s.col >= ini && s.col < fi) t.sillaba(s.text, temps + s.col - ini, repetida);
    }

    /** [CA] La finestra amb la lletra en vers. / [EN] The lyrics window. */
    static void mostraVers(MyController c) {
        String titol = c.getAllPurposeScore().getTitle();
        JTextArea a = new JTextArea(lletraEnVers(c));
        a.setEditable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setFont(UIManager.getFont("Label.font"));
        a.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        a.setCaretPosition(0);
        JDialog d = new JDialog(c.getUi(), titol == null || titol.isBlank() ? I18n.t("myLyrics.label") : titol, false);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JButton copia = new JButton(I18n.t("lyrics.text.copy"));
        copia.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(a.getText()), null));
        JButton tanca = new JButton(I18n.t("lyrics.text.close"));
        tanca.addActionListener(e -> d.dispose());
        JPanel sota = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        sota.add(copia);
        sota.add(tanca);
        d.add(new JScrollPane(a), BorderLayout.CENTER);
        d.add(sota, BorderLayout.SOUTH);
        d.getRootPane().setDefaultButton(tanca);
        d.pack();
        Dimension p = d.getSize();
        d.setSize(Math.max(420, Math.min(p.width, 700)), Math.max(300, Math.min(p.height + 20, (int) (Settings.getScreenHeight() * 0.85))));
        d.setLocationRelativeTo(c.getUi());
        d.setVisible(true);
    }
}
