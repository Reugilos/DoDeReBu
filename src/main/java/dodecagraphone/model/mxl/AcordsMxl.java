package dodecagraphone.model.mxl;

import dodecagraphone.model.chord.Chord;
import dodecagraphone.model.chord.ChordSymbols;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.w3c.dom.Element;

/**
 * [CA] Traducció entre els acords de l'aplicació ({@code Do[0,4,7,10]/-5}) i
 * l'element {@code <harmony>} del MusicXML. Un acord que no té cap nom es desa amb
 * l'arrel i els intervals com a text ({@code C[0,1,6]}), que també es torna a llegir.
 * <p>
 * [EN] Translation between the app's chords and the MusicXML {@code <harmony>} element.
 */
final class AcordsMxl {

    private AcordsMxl() {}

    private static final String[] DODECA = {"Do", "De", "Re", "Ri", "Mi", "Fa", "Fo", "So", "Sa", "La", "Li", "Ti"};

    /** kind, text que es veu, intervals (≤ 11 i, si cal, novenes i més), graus afegits. */
    private static final Object[][] TIPUS = {
        {"major", "", new int[]{0, 4, 7}, ""},
        {"minor", "m", new int[]{0, 3, 7}, ""},
        {"diminished", "dim", new int[]{0, 3, 6}, ""},
        {"augmented", "aug", new int[]{0, 4, 8}, ""},
        {"suspended-second", "sus2", new int[]{0, 2, 7}, ""},
        {"suspended-fourth", "sus4", new int[]{0, 5, 7}, ""},
        {"power", "5", new int[]{0, 7}, ""},
        {"major-seventh", "maj7", new int[]{0, 4, 7, 11}, ""},
        {"minor-seventh", "m7", new int[]{0, 3, 7, 10}, ""},
        {"dominant", "7", new int[]{0, 4, 7, 10}, ""},
        {"half-diminished", "m7b5", new int[]{0, 3, 6, 10}, ""},
        {"diminished-seventh", "dim7", new int[]{0, 3, 6, 9}, ""},
        {"augmented-seventh", "7#5", new int[]{0, 4, 8, 10}, ""},
        {"major-minor", "m(maj7)", new int[]{0, 3, 7, 11}, ""},
        {"major-sixth", "6", new int[]{0, 4, 7, 9}, ""},
        {"minor-sixth", "m6", new int[]{0, 3, 7, 9}, ""},
        {"dominant", "7b5", new int[]{0, 4, 6, 10}, "5,-1,alter"},
        {"suspended-second", "7sus2", new int[]{0, 2, 7, 10}, "7,0,add"},
        {"suspended-fourth", "7sus4", new int[]{0, 5, 7, 10}, "7,0,add"},
        {"major-ninth", "maj9", new int[]{0, 4, 7, 11, 14}, ""},
        {"minor-ninth", "m9", new int[]{0, 3, 7, 10, 14}, ""},
        {"dominant-ninth", "9", new int[]{0, 4, 7, 10, 14}, ""},
        {"half-diminished", "m9b5", new int[]{0, 3, 6, 10, 14}, "9,0,add"},
        {"major", "add9", new int[]{0, 4, 7, 14}, "9,0,add"},
        {"minor", "madd9", new int[]{0, 3, 7, 14}, "9,0,add"},
    };

    /** Altres menes que només es llegeixen. */
    private static final Map<String, int[]> NOMES_LECTURA = Map.of(
        "dominant-11th", new int[]{0, 4, 7, 10, 14, 17}, "major-11th", new int[]{0, 4, 7, 11, 14, 17},
        "minor-11th", new int[]{0, 3, 7, 10, 14, 17}, "dominant-13th", new int[]{0, 4, 7, 10, 14, 21},
        "major-13th", new int[]{0, 4, 7, 11, 14, 21}, "minor-13th", new int[]{0, 3, 7, 10, 14, 21},
        "pedal", new int[]{0});

    /** interval → grau, alteració, text. */
    private static final TreeMap<Integer, String[]> TENSIONS = new TreeMap<>(Map.of(
        13, new String[]{"9", "-1", "b9"}, 14, new String[]{"9", "0", "9"}, 15, new String[]{"9", "1", "#9"},
        17, new String[]{"11", "0", "11"}, 18, new String[]{"11", "1", "#11"},
        20, new String[]{"13", "-1", "b13"}, 21, new String[]{"13", "0", "13"}));

    /** [CA] Cert si l'acord té arrel i intervals (si no, és text lliure). / [EN] True if it is a real chord. */
    static boolean teNotes(String acord) {
        Chord c = new Chord(acord);
        return c.isValidChord() && c.getShape() != null && c.getShape().length > 0;
    }

    /**
     * [CA] L'element {@code <harmony>}.
     * @param fifths [CA] armadura vigent, per escriure bé l'arrel / [EN] key signature, for spelling
     * @param offset [CA] desplaçament en divisions, o 0 / [EN] offset in divisions, or 0
     */
    static String aXml(String acord, int fifths, int offset) {
        Chord c = new Chord(acord);
        int arrel = Math.floorMod(c.getMidiRoot(), 12);
        int[] ivs = Arrays.stream(c.getShape()).distinct().sorted().toArray();
        StringBuilder graus = new StringBuilder();
        String kind = null, text = null;
        Object[] t = tipus(ivs);
        if (t == null) {
            int[] base = Arrays.stream(ivs).filter(i -> i < 12).toArray();
            t = tipus(base);
            StringBuilder tens = new StringBuilder();
            for (int i : ivs) if (i > 11) {
                String[] g = TENSIONS.get(i);
                if (g == null) { t = null; break; }
                graus.append(grau(g[0], g[1], "add"));
                tens.append(tens.length() > 0 ? "," : "").append(g[2]);
            }
            if (t != null) text = t[1] + "(" + tens + ")";
        } else text = (String) t[1];
        if (t == null) {
            kind = "other";
            graus.setLength(0);
            text = Arrays.toString(ivs).replace(" ", "");
        } else {
            kind = (String) t[0];
            if (!((String) t[3]).isEmpty()) {
                String[] g = ((String) t[3]).split(",");
                graus.insert(0, grau(g[0], g[1], g[2]));
            }
        }
        StringBuilder sb = new StringBuilder("<harmony print-frame=\"no\"><root>").append(nota(arrel, fifths, "root"))
                .append("</root><kind").append(text.isEmpty() ? "" : " text=\"" + text + "\"").append(">").append(kind).append("</kind>");
        if (c.getBass() != Chord.NULL_BASS)
            sb.append("<bass>").append(nota(Math.floorMod(c.getMidiBass(), 12), fifths, "bass")).append("</bass>");
        sb.append(graus);
        if (offset != 0) sb.append("<offset>").append(offset).append("</offset>");
        return sb.append("</harmony>\n").toString();
    }

    private static Object[] tipus(int[] ivs) {
        for (Object[] t : TIPUS) if (Arrays.equals((int[]) t[2], ivs)) return t;
        return null;
    }

    private static String grau(String valor, String alter, String mena) {
        return "<degree print-object=\"no\"><degree-value>" + valor + "</degree-value><degree-alter>" + alter
                + "</degree-alter><degree-type>" + mena + "</degree-type></degree>";
    }

    private static String nota(int pc, int fifths, String nom) {
        int[] sa = Alcades.pasIAlteracio(pc, fifths, true);
        return "<" + nom + "-step>" + "CDEFGAB".charAt(sa[0]) + "</" + nom + "-step>"
                + (sa[1] != 0 ? "<" + nom + "-alter>" + sa[1] + "</" + nom + "-alter>" : "");
    }

    /**
     * [CA] Llegeix un {@code <harmony>}. Torna {@code null} si no hi ha acord (N.C.).
     * @param trans [CA] semitons que cal sumar per tenir l'arrel que sona / [EN] semitones to concert pitch
     */
    static String deXml(Element h, int trans) {
        Element root = Xml.fill(h, "root"), kind = Xml.fill(h, "kind");
        String text = kind == null ? "" : kind.getAttribute("text").trim();
        if (root == null) return text.isEmpty() ? null : text;
        int arrel = Math.floorMod(Xml.classe(root, "root") + trans, 12);
        String k = kind == null ? "major" : kind.getTextContent().trim();
        if (k.equals("none") && text.isEmpty()) return null;
        int[] base = null;
        for (Object[] t : TIPUS) if (t[0].equals(k)) { base = (int[]) t[2]; break; }
        if (base == null) base = NOMES_LECTURA.get(k);
        TreeSet<Integer> ivs = new TreeSet<>();
        if (base != null) {
            for (int i : base) ivs.add(i);
            for (Element d : Xml.fills(h, "degree")) {
                int v = Xml.enter(d, "degree-value", 0), a = Xml.enter(d, "degree-alter", 0);
                String mena = Xml.text(d, "degree-type");
                if (v < 1) continue;
                int iv = new int[]{0, 2, 4, 5, 7, 9, 10}[(v - 1) % 7] + 12 * ((v - 1) / 7);
                if ("add".equals(mena)) ivs.add(iv + a);
                else {
                    // «alter» i «subtract» parlen del grau que ja hi ha.
                    Integer hi = grauPresent(ivs, v);
                    if (hi != null) ivs.remove(hi);
                    if ("alter".equals(mena)) ivs.add((hi != null ? hi : iv) + a);
                }
            }
        } else if (text.startsWith("[") && text.endsWith("]")) {
            for (String s : text.substring(1, text.length() - 1).split(",")) {
                try { ivs.add(Integer.parseInt(s.trim())); } catch (NumberFormatException e) { ivs.clear(); break; }
            }
        }
        StringBuilder sb = new StringBuilder(DODECA[arrel]);
        if (ivs.isEmpty()) {
            // Una mena desconeguda: es prova de llegir el text com ho faria el diàleg d'acords.
            String[] anglo = {"C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"};
            String conv = null;
            try { conv = ChordSymbols.detectAndConvert(anglo[arrel] + text.replace(" ", ""), null); } catch (RuntimeException e) { /* text lliure */ }
            if (conv == null || !teNotes(conv)) return anglo[arrel] + text;
            sb = new StringBuilder(conv);
        } else sb.append(ivs.toString().replace(" ", ""));
        Element bass = Xml.fill(h, "bass");
        if (bass != null) {
            int b = Math.floorMod(Xml.classe(bass, "bass") + trans, 12) - arrel - 12;
            if (b < -11) b += 12;
            if (sb.indexOf("/") < 0) sb.append("/").append(b);
        }
        return new Chord(sb.toString()).basicString();
    }

    private static Integer grauPresent(TreeSet<Integer> ivs, int grau) {
        int[][] zona = {{0, 0}, {1, 3}, {3, 4}, {5, 6}, {6, 8}, {8, 9}, {9, 11}};
        int[] z = zona[(grau - 1) % 7];
        int oct = 12 * ((grau - 1) / 7);
        for (int i : ivs) if (i >= z[0] + oct && i <= z[1] + oct) return i;
        return null;
    }
}
