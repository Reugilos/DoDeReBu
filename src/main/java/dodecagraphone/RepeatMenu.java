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
import dodecagraphone.ui.MyDialogs;
import dodecagraphone.ui.Settings;

import java.awt.BorderLayout;
import java.awt.Component;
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
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;

/**
 * [CA] Els dos menús de les repeticions: el del botó de marques (posar-ne una o buscar-les
 * totes) i el del botó de la caixa de la lletra (triar la volta o l'estrofa i veure la
 * lletra sencera en vers).
 * <p>
 * [EN] The two repeat menus: the marks button (place one, or detect them all) and the
 * lyrics box button (choose the pass or verse, or read the whole lyrics as verse).
 *
 * @author Claude IA
 * @version 5.0
 */
final class RepeatMenu {

    private RepeatMenu() {}

    /** [CA] Les marques en l'ordre del menú; {@code null} és un separador. / [EN] Marks in menu order. */
    private static final String[] MARQUES = {
        RepeatMarks.START, RepeatMarks.BACK, RepeatMarks.ENDING, RepeatMarks.ENDING_STOP, null,
        RepeatMarks.SEGNO, RepeatMarks.CODA, RepeatMarks.TO_CODA, RepeatMarks.FINE, null,
        RepeatMarks.DC, RepeatMarks.DC_FINE, RepeatMarks.DC_CODA,
        RepeatMarks.DS, RepeatMarks.DS_FINE, RepeatMarks.DS_CODA, null};

    /** [CA] Nom d'una marca per a l'usuari. / [EN] Name of a mark for the user. */
    static String nom(String marca) {
        if (RepeatMarks.times(marca) > 2) return I18n.f("repeat.name.backN", String.valueOf(RepeatMarks.times(marca)));
        if (RepeatMarks.endingNumber(marca) > 0) return I18n.f("repeat.name.endingN", String.valueOf(RepeatMarks.endingNumber(marca)));
        return I18n.t("repeat.name." + marca);
    }

    // ── El botó de marques ───────────────────────────────────────────────────

    /** [CA] El menú del botó de repeticions. / [EN] The repeat button's menu. */
    static JPopupMenu marques(MyController c) {
        JPopupMenu m = new JPopupMenu();
        Font f = UIManager.getFont("Label.font").deriveFont(Font.BOLD);
        for (String marca : MARQUES) {
            if (marca == null) { m.addSeparator(); continue; }
            String rotul = RepeatMarks.label(marca.equals(RepeatMarks.ENDING) ? RepeatMarks.ENDING + 1 : marca);
            JMenuItem it = new JMenuItem(I18n.t("repeat.name." + marca), DrawKit.iconaDeRepeticio(rotul, f));
            it.addActionListener(e -> {
                String t = concreta(c, marca, null);
                if (t != null) c.startRepeatMark(t);
            });
            m.add(it);
        }
        JMenuItem busca = new JMenuItem(I18n.t("repeat.detect"));
        busca.addActionListener(e -> detecta(c));
        m.add(busca);
        return m;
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

    /** [CA] El menú del botó de la caixa de la lletra. / [EN] The lyrics box button's menu. */
    static JPopupMenu lletra(MyController c) {
        MyLyrics ly = c.getMyLyrics();
        RepeatPlan pla = c.getRepeatPlan();
        int voltes = pla == null ? 0 : pla.voltes();
        int escrites = ly.nombreEstrofes(ly.getDisplayTrackId());
        int ara = ly.getEstrofa();
        int n = Math.max(Math.max(1, voltes), Math.max(escrites, ara));
        JPopupMenu m = new JPopupMenu();
        ButtonGroup g = new ButtonGroup();
        for (int v = 1; v <= n; v++) {
            final int tria = v;
            JRadioButtonMenuItem it = new JRadioButtonMenuItem(nomDeVolta(v <= voltes, v), v == ara);
            it.addActionListener(e -> { ly.setEstrofa(tria); c.drawFull(true); });
            g.add(it);
            m.add(it);
        }
        if (n == Math.max(escrites, voltes)) {
            JMenuItem nova = new JMenuItem(I18n.t("lyrics.menu.newVerse"));
            nova.addActionListener(e -> { ly.setEstrofa(n + 1); c.drawFull(true); });
            m.add(nova);
        }
        m.addSeparator();
        JMenuItem vers = new JMenuItem(I18n.t("lyrics.menu.fullText"));
        vers.setEnabled(escrites > 0);
        vers.addActionListener(e -> mostraVers(c));
        m.add(vers);
        return m;
    }

    /**
     * [CA] La lletra sencera en vers, en l'ordre en què es canta: amb marques de
     * repetició, seguint-les; al final, les estrofes que cap volta no canta.
     * [EN] The whole lyrics as verse, in singing order; verses no pass sings go last.
     */
    static String lletraEnVers(MyController c) {
        MyLyrics ly = c.getMyLyrics();
        if (ly.isEditMode()) ly.exitEditMode();
        int pista = ly.getDisplayTrackId();
        Map<Integer, TreeSet<Integer>> cols = ly.columnesPerEstrofa(pista);
        RepeatPlan pla = c.getRepeatPlan();
        VerseText t = new VerseText();
        Set<Integer> cantades = new HashSet<>();
        if (pla != null) {
            int temps = 0;
            for (RepeatPlan.Tros tr : pla.cantats(cols)) {
                if (tr.salt) t.salt();
                if (tr.estrofa > 0) {
                    cantades.add(tr.estrofa);
                    afegeix(t, ly, pista, tr.estrofa, tr.ini, tr.fi, temps);
                }
                temps += tr.fi - tr.ini;
            }
            t.estrofa();
        }
        for (Integer v : new TreeSet<>(cols.keySet())) {
            if (cantades.contains(v)) continue;
            afegeix(t, ly, pista, v, 0, Integer.MAX_VALUE, 0);
            t.estrofa();
        }
        return t.text();
    }

    private static void afegeix(VerseText t, MyLyrics ly, int pista, int v, int ini, int fi, int temps) {
        List<MyLyrics.LyricSegment> l = new ArrayList<>(ly.getLyricsByTrack().getOrDefault(MyLyrics.clau(pista, v), List.of()));
        l.sort((a, b) -> Integer.compare(a.col, b.col));
        for (MyLyrics.LyricSegment s : l) if (s.col >= ini && s.col < fi) t.sillaba(s.text, temps + s.col - ini);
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

    /** [CA] Obre un menú sobre el panell. / [EN] Opens a menu over the panel. */
    static void obre(JPopupMenu m, Component on, int x, int y) {
        javax.swing.SwingUtilities.invokeLater(() -> m.show(on, x, y));
    }
}
