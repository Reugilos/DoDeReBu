package dodecagraphone.model.mxl;

import dodecagraphone.model.InstrumentRange;
import dodecagraphone.model.RepeatMarks;
import dodecagraphone.model.component.MyGridScore.ScoreChange;
import dodecagraphone.model.mxl.Partitura.Nota;
import dodecagraphone.model.mxl.Partitura.Pista;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

/**
 * [CA] Llegeix un MusicXML ({@code .mxl}, {@code .musicxml}, {@code .xml}) i en fa una
 * {@link Partitura}. Les repeticions es queden plegades, amb les seves marques
 * ({@link RepeatMarks}) i una estrofa de lletra per passada.
 * <p>
 * [EN] Reads a MusicXML file into a {@link Partitura}. Repeats stay
 * folded, with their marks and one lyric verse per pass.
 */
public final class MxlLector {

    private static final long MAX_BYTES = 200L * 1024 * 1024;

    private final int q;
    private final int volumPerDefecte;
    /** [CA] Notes que no queien exactament en una columna. / [EN] Notes not falling exactly on a column. */
    public int arrodonides = 0;
    /** [CA] Compassos irregulars (5/8, 7/8…) que es veuen amb les figures doblades. / [EN] Irregular meters found. */
    public final TreeSet<String> compassosIrregulars = new TreeSet<>();

    public MxlLector(int q, int volumPerDefecte) {
        this.q = q;
        this.volumPerDefecte = volumPerDefecte;
    }

    // ── Fitxer ──────────────────────────────────────────────────────────────

    public Partitura llegeix(File f) throws IOException {
        byte[] b = Files.readAllBytes(f.toPath());
        if (b.length > 3 && b[0] == 'P' && b[1] == 'K') b = descomprimeix(b);
        Element arrel;
        try {
            DocumentBuilderFactory df = DocumentBuilderFactory.newInstance();
            df.setExpandEntityReferences(false);
            df.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            df.setFeature("http://xml.org/sax/features/external-general-entities", false);
            df.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            DocumentBuilder db = df.newDocumentBuilder();
            db.setErrorHandler(null);
            db.setEntityResolver((p, s) -> new InputSource(new StringReader("")));
            arrel = db.parse(new ByteArrayInputStream(b)).getDocumentElement();
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException(e.getMessage(), e);
        }
        if (!arrel.getNodeName().equals("score-partwise")) throw new IOException("<" + arrel.getNodeName() + ">");
        return partitura(arrel);
    }

    private static byte[] descomprimeix(byte[] zip) throws IOException {
        Map<String, byte[]> m = new LinkedHashMap<>();
        long total = 0;
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                String nom = e.getName();
                String lower = nom.toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".xml") && !lower.endsWith(".musicxml")) continue;
                byte[] d = llegeix(z, MAX_BYTES - total);
                total += d.length;
                m.put(nom, d);
            }
        }
        byte[] c = m.get("META-INF/container.xml");
        if (c != null) {
            Matcher r = Pattern.compile("full-path\\s*=\\s*[\"']([^\"']+)[\"']").matcher(new String(c, StandardCharsets.UTF_8));
            while (r.find()) if (m.containsKey(r.group(1))) return m.get(r.group(1));
        }
        for (Map.Entry<String, byte[]> e : m.entrySet()) if (!e.getKey().startsWith("META-INF")) return e.getValue();
        throw new IOException("MXL: no score inside");
    }

    private static byte[] llegeix(InputStream in, long max) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0; ) {
            o.write(buf, 0, n);
            if (o.size() > max) throw new IOException("MXL: too large");
        }
        return o.toByteArray();
    }

    // ── El que hi ha escrit ─────────────────────────────────────────────────

    /** [CA] Compàs: temps i figura de l'aplicació, i columnes per negra. */
    private final class Metre {
        final int temps, figura, colsNegra;
        final double negres;
        Metre(int num, int den) {
            negres = 4.0 * num / den;
            int t = num, f = den, c = q;
            if (den == 1) { t = num * 2; f = 2; c = q / 2; }
            else if (den == 2) c = q / 2;
            else if (den == 8 && num % 3 == 0) t = num / 3;
            else if (den >= 8) {
                f = 4;
                if (num * 4 % den == 0) t = num * 4 / den;
                else if (num * 8 % den == 0 && num * 8 / den % 3 == 0) { f = 8; t = num * 8 / den / 3; }
                else { c = q * den / 4; compassosIrregulars.add(num + "/" + den); }
            }
            temps = t; figura = f; colsNegra = c;
        }
        int cols() { return temps * MidiColumnes.colsTemps(q, figura); }
        boolean igual(Metre m) { return m != null && temps == m.temps && figura == m.figura && colsNegra == m.colsNegra; }
    }

    private static final class NotaX {
        double a, b;
        int pitch;
        Integer vel;
        boolean ve, segueix;
        TreeMap<Integer, String> lletra = new TreeMap<>();
    }

    /** [CA] El que canvia a una posició: el camp que toqui no és null. */
    private static final class Canvi {
        double pos;
        Double tempo;
        Integer clau; char mode;
        Integer part, volum, programa;
    }

    /** [CA] Un compàs de tot el sistema. */
    private static final class CompasX {
        final Compas c = new Compas();
        Metre metre;
        double llarg = 0;
        final List<Canvi> canvis = new ArrayList<>();
        final TreeMap<Double, String> acords = new TreeMap<>(), titols = new TreeMap<>();
        final Map<Integer, List<NotaX>> notes = new HashMap<>();
    }

    private final List<CompasX> xs = new ArrayList<>();
    private final Map<String, String> camps = new LinkedHashMap<>();
    private final Set<String> textos = new HashSet<>();
    private final Map<String, Integer> instruments = new HashMap<>();

    private Partitura partitura(Element arrel) throws IOException {
        Partitura p = new Partitura(q);
        p.titol = Xml.text(arrel, "work", "work-title");
        if (p.titol.isEmpty()) p.titol = Xml.text(arrel, "movement-title");
        Element ident = Xml.fill(arrel, "identification");
        if (ident != null) {
            for (Element c : Xml.fills(ident, "creator"))
                if (p.autor.isEmpty() || c.getAttribute("type").equals("composer")) p.autor = c.getTextContent().trim();
            Element misc = Xml.fill(ident, "miscellaneous");
            if (misc != null) for (Element c : Xml.fills(misc, "miscellaneous-field"))
                if (c.getAttribute("name").startsWith(MxlEscriptor.CAMP))
                    camps.put(c.getAttribute("name").substring(MxlEscriptor.CAMP.length()), c.getTextContent());
        }
        Map<Integer, Map<String, String>> dadesPista = new TreeMap<>();
        List<Map<String, String>> perPart = new ArrayList<>();
        for (Map.Entry<String, String> e : camps.entrySet()) {
            String k = e.getKey(), v = e.getValue();
            if (k.startsWith("ajust.") && Partitura.esAjust(k.substring(6) + "=")) p.ajustos.add(k.substring(6) + "=" + v);
            else if (k.startsWith("text.")) textos.add(v.trim());
            else if (k.startsWith("instrument.")) instruments.put(v.trim(), (int) Xml.real(k.substring(11), 0));
            else if (k.startsWith("pista.")) {
                Map<String, String> d = new LinkedHashMap<>();
                for (String s : v.trim().split("&")) {
                    int i = s.indexOf('=');
                    if (i > 0) d.put(s.substring(0, i), URLDecoder.decode(s.substring(i + 1), StandardCharsets.UTF_8));
                }
                dadesPista.put((int) Xml.real(d.getOrDefault("id", ""), -1), d);
                perPart.add(d);
            }
        }

        // Parts
        Map<String, Element> defs = new HashMap<>();
        Element pl = Xml.fill(arrel, "part-list");
        if (pl != null) for (Element sp : Xml.fills(pl, "score-part")) defs.put(sp.getAttribute("id"), sp);
        List<Element> parts = Xml.fills(arrel, "part");
        if (parts.isEmpty()) throw new IOException("MusicXML: no parts");
        List<Pista> pistes = new ArrayList<>();
        Pista bateria = null;
        int normals = 0;
        for (int i = 0; i < parts.size(); i++) {
            Element def = defs.get(parts.get(i).getAttribute("id"));
            Pista t = new Pista();
            t.nom = def == null ? "" : Xml.text(def, "part-name");
            Map<String, Integer> sons = new HashMap<>();
            boolean perc = def != null && instrument(def, t, sons);
            Element clef = primer(parts.get(i), "clef");
            perc |= clef != null && Xml.text(clef, "sign").equals("percussion");
            Map<String, String> d = null;
            for (Map<String, String> x : perPart)
                if ((x.getOrDefault("nom", "").equals(t.nom) || x.getOrDefault("nom", "").isBlank()) && ("" + i).equals(x.get("part"))) d = x;
            if (d == null) for (Map<String, String> x : perPart)
                if (!"-1".equals(x.get("part")) && !t.nom.isEmpty() && t.nom.equals(x.get("nom"))) d = x;
            if (d != null) dades(t, d);
            if (d != null && ("" + Partitura.ID_ACORDS).equals(d.get("id"))) t.id = Partitura.ID_ACORDS;
            else if (perc) {
                t.id = Partitura.ID_BATERIA;
                if (bateria == null) bateria = t; else t = bateria;      // totes les percussions, a la pista de bateria
            } else t.id = normals++;
            t.dades.putIfAbsent("velocity", "" + volumPerDefecte);
            t.dades.putIfAbsent("visible", "true");
            t.dades.putIfAbsent("audible", "true");
            llegeixPart(parts.get(i), i, sons);
            pistes.add(t);
        }
        int canal = 0;
        for (Pista t : pistes) {
            if (t.esBateria()) t.canal = 9;
            else if (t.esAcords()) t.canal = 15;
            else {
                t.canal = canal++;
                if (canal == 9) canal++;
                if (canal >= 15) canal = 0;
            }
            if (!p.pistes.contains(t)) p.pistes.add(t);
        }
        // La pista d'acords i la de bateria hi són sempre, com en una partitura nova.
        for (int id : new int[]{Partitura.ID_ACORDS, Partitura.ID_BATERIA}) {
            if (p.pista(id) != null) continue;
            Pista t = new Pista();
            t.id = id;
            boolean ac = id == Partitura.ID_ACORDS;
            t.nom = ac ? "ChordTrack" : "DrumsTrack";
            t.canal = ac ? 15 : 9;
            if (dadesPista.containsKey(id)) dades(t, dadesPista.get(id));
            t.dades.putIfAbsent("velocity", "" + (ac ? volumPerDefecte : 63));
            t.dades.putIfAbsent("visible", ac ? "false" : "true");
            t.dades.putIfAbsent("audible", "true");
            p.pistes.add(t);
        }
        escriu(p, pistes);
        for (Pista t : p.pistes) neteja(t);
        p.pistes.sort(Comparator.comparingInt(t -> t.id));
        if (camps.containsKey("compassosPerPantalla"))
            p.canvi(0).nMeasuresCam = (int) Xml.real(camps.get("compassosPerPantalla"), 4);
        return p;
    }

    private static void dades(Pista t, Map<String, String> d) {
        for (Map.Entry<String, String> e : d.entrySet()) {
            if (e.getKey().equals("nom")) t.nom = e.getValue();
            else if (e.getKey().equals("programa")) t.programa = (int) Xml.real(e.getValue(), t.programa);
            else if (!e.getKey().equals("part") && !e.getKey().equals("id")) t.dades.put(e.getKey(), e.getValue());
        }
    }

    private static Element primer(Element e, String nom) {
        return (Element) e.getElementsByTagName(nom).item(0);
    }

    /** [CA] Llegeix l'instrument d'una part. Torna cert si és percussió. */
    private static boolean instrument(Element def, Pista t, Map<String, Integer> sons) {
        boolean perc = false;
        String so = "";
        Element si = Xml.fill(def, "score-instrument");
        if (si != null) so = Xml.text(si, "instrument-sound");
        boolean primer = true;
        for (Element m : Xml.fills(def, "midi-instrument")) {
            int un = Xml.enter(m, "midi-unpitched", 0);
            if (un > 0) sons.put(m.getAttribute("id"), un - 1);
            if (Xml.enter(m, "midi-channel", 0) == 10) perc = true;
            if (primer) t.programa = Math.max(0, Math.min(127, Xml.enter(m, "midi-program", 1) - 1));
            primer = false;
        }
        if (primer && !so.isEmpty()) {           // sense MIDI: es busca pel nom del so
            String[] mots = so.split("[.\\-]");
            for (int pr = 0; pr < 128; pr++)
                if (InstrumentRange.getGmName(pr).toLowerCase(Locale.ROOT).contains(mots[mots.length - 1])) { t.programa = pr; break; }
        }
        return perc;
    }

    private void llegeixPart(Element part, int num, Map<String, Integer> sons) {
        double div = 1;
        int trans = 0;
        List<Element> ms = Xml.fills(part, "measure");
        Metre metre = null;
        TreeSet<Integer> casella = new TreeSet<>();
        for (int i = 0; i < ms.size(); i++) {
            while (xs.size() <= i) xs.add(new CompasX());
            CompasX x = xs.get(i);
            List<NotaX> notes = x.notes.computeIfAbsent(num, k -> new ArrayList<>());
            double pos = 0, max = 0, ultima = 0;
            for (Element e : Xml.fills(ms.get(i), null)) {
                switch (e.getNodeName()) {
                    case "attributes": {
                        div = Xml.real(Xml.text(e, "divisions"), div);
                        Element tr = Xml.fill(e, "transpose");
                        if (tr != null) trans = Xml.enter(tr, "chromatic", 0) + 12 * Xml.enter(tr, "octave-change", 0);
                        Element t = Xml.fill(e, "time");
                        if (t != null && Xml.fill(t, "beats") != null) {
                            int n = 0;
                            for (String s : Xml.text(t, "beats").split("\\+")) n += (int) Xml.real(s, 0);
                            metre = new Metre(Math.max(1, n), Math.max(1, Xml.enter(t, "beat-type", 4)));
                        }
                        Element k = Xml.fill(e, "key");
                        if (k != null && Xml.fill(k, "fifths") != null) {
                            Canvi c = canvi(x, pos);
                            int f = Xml.enter(k, "fifths", 0);
                            // L'armadura d'un instrument transpositor, tornada al to que sona.
                            int g = Math.floorMod(trans, 12) * 7 % 12;
                            f += g > 6 ? g - 12 : g;
                            c.clau = f > 7 ? f - 12 : f < -7 ? f + 12 : f;
                            c.mode = Xml.text(k, "mode").equals("minor") ? 'm' : 'M';
                        }
                        break;
                    }
                    case "backup": pos = Math.max(0, pos - Xml.real(Xml.text(e, "duration"), 0) / div); break;
                    case "forward": pos += Xml.real(Xml.text(e, "duration"), 0) / div; max = Math.max(max, pos); break;
                    case "note": {
                        if (Xml.fill(e, "grace") != null) break;
                        double dur = Xml.real(Xml.text(e, "duration"), 0) / div;
                        double a = pos;
                        if (Xml.fill(e, "chord") != null) a = ultima;
                        else { ultima = pos; pos += dur; max = Math.max(max, pos); }
                        if (Xml.fill(e, "rest") != null || Xml.fill(e, "cue") != null || dur <= 0) break;
                        NotaX n = nota(e, trans, sons);
                        if (n == null) break;
                        n.a = a;
                        n.b = a + dur;
                        notes.add(n);
                        break;
                    }
                    case "harmony": {
                        double h = pos + Xml.real(Xml.text(e, "offset"), 0) / div;
                        String a = AcordsMxl.deXml(e, trans);
                        if (a != null) x.acords.putIfAbsent(Math.max(0, h), a);
                        break;
                    }
                    case "direction": direccio(e, x, num, Math.max(0, pos + Xml.real(Xml.text(e, "offset"), 0) / div)); break;
                    case "sound": so(e, x, num, pos, ""); break;
                    case "barline": barra(e, x.c, casella); break;
                    default:
                }
            }
            if (num == 0) x.c.casella.addAll(casella);
            if (num == 0 && x.c.fiCasella) casella.clear();
            if (metre != null && x.metre == null) x.metre = metre;
            x.llarg = Math.max(x.llarg, max);
        }
    }

    private static Canvi canvi(CompasX x, double pos) {
        Canvi c = new Canvi();
        c.pos = pos;
        x.canvis.add(c);
        return c;
    }

    private NotaX nota(Element e, int trans, Map<String, Integer> sons) {
        NotaX n = new NotaX();
        Element p = Xml.fill(e, "pitch"), u = Xml.fill(e, "unpitched");
        if (p != null) n.pitch = 12 * (Xml.enter(p, "octave", 4) + 1) + Alcades.semitons(Math.max(0, "CDEFGAB".indexOf((Xml.text(p, "step") + "C").charAt(0)))) + Xml.enter(p, "alter", 0);
        else if (u != null) {
            Element i = Xml.fill(e, "instrument");
            Integer so = i == null ? null : sons.get(i.getAttribute("id"));
            if (so == null) so = sons.size() == 1 ? sons.values().iterator().next() : 38;
            n.pitch = so;
        } else return null;
        if (p != null) n.pitch += trans;
        if (n.pitch < 0 || n.pitch > 127) return null;
        if (e.hasAttribute("dynamics")) n.vel = volum(Xml.real(e.getAttribute("dynamics"), 88));
        for (Element t : Xml.fills(e, "tie")) {
            if (t.getAttribute("type").equals("stop")) n.ve = true;
            if (t.getAttribute("type").equals("start")) n.segueix = true;
        }
        for (Element l : Xml.fills(e, "lyric")) {
            StringBuilder sb = new StringBuilder();
            String syl = "";
            for (Element c : Xml.fills(l, null)) {
                if (c.getNodeName().equals("text")) sb.append(c.getTextContent());
                else if (c.getNodeName().equals("elision")) sb.append("_");
                else if (c.getNodeName().equals("syllabic")) syl = c.getTextContent().trim();
            }
            String t = sb.toString().replace(MxlEscriptor.ELISIO, "_");
            if (t.isEmpty()) continue;
            if (syl.equals("begin") || syl.equals("middle")) t += "-";
            Matcher m = Pattern.compile("\\d+").matcher(l.getAttribute("number"));
            n.lletra.putIfAbsent(m.find() ? Math.max(1, Integer.parseInt(m.group())) : 1, t);
        }
        return n;
    }

    private static int volum(double pct) {
        return (int) Math.max(1, Math.min(127, Math.round(pct * 0.9)));
    }

    private static final Map<String, Integer> MATISOS = Map.of("ppp", 16, "pp", 33, "p", 49, "mp", 64, "mf", 80, "f", 96, "ff", 112, "fff", 126);

    private void direccio(Element d, CompasX x, int num, double pos) {
        StringBuilder text = new StringBuilder();
        Double metronom = null;
        String matis = null, signe = "";
        for (Element dt : Xml.fills(d, "direction-type")) for (Element e : Xml.fills(dt, null)) {
            switch (e.getNodeName()) {
                case "words": text.append(e.getTextContent()); break;
                case "rehearsal": {
                    String tp = ScoreChange.netejaPart(e.getTextContent());
                    if (tp != null) x.titols.putIfAbsent(pos, tp);
                    break;
                }
                case "segno": case "coda": signe = e.getNodeName(); break;
                case "symbol":
                    if (e.getTextContent().trim().equals("segno")) signe = "segno";
                    if (e.getTextContent().trim().equals("coda")) signe = "coda";
                    break;
                case "metronome": {
                    double v = Xml.real(Xml.text(e, "per-minute").replaceAll("[^0-9.]", ""), 0);
                    Map<String, Double> u = Map.of("whole", 4.0, "half", 2.0, "quarter", 1.0, "eighth", 0.5, "16th", 0.25);
                    if (v > 0) metronom = v * u.getOrDefault(Xml.text(e, "beat-unit"), 1.0) * (Xml.fill(e, "beat-unit-dot") != null ? 1.5 : 1);
                    break;
                }
                case "dynamics":
                    for (Element m : Xml.fills(e, null)) if (MATISOS.containsKey(m.getNodeName())) matis = m.getNodeName();
                    break;
                default:
            }
        }
        String t = text.toString();
        if (t.indexOf('\uE047') >= 0 || t.contains("\uD834\uDD0B")) signe = "segno";
        if (t.indexOf('\uE048') >= 0 || t.contains("\uD834\uDD0C")) signe = "coda";
        t = t.replaceAll("[\uE000-\uF8FF]", " ").replace("\uD834\uDD0B", " ").replace("\uD834\uDD0C", " ").replaceAll("\\s+", " ").trim();
        Element so = Xml.fill(d, "sound");
        boolean tempo = so != null && so.hasAttribute("tempo");
        if (metronom != null && !tempo) canvi(x, pos).tempo = metronom;
        if (matis != null && (so == null || !so.hasAttribute("dynamics"))) {
            Canvi c = canvi(x, pos);
            c.part = num;
            c.volum = MATISOS.get(matis);
        }
        signes(x, pos, t, signe, so);
        if (so != null) so(so, x, num, pos, t);
        if (textos.contains(t)) x.acords.putIfAbsent(pos, t);
        else if (instruments.containsKey(t)) {
            Canvi c = canvi(x, pos);
            c.part = num;
            c.programa = instruments.get(t);
        }
    }

    /** [CA] Segno, coda, Fine, D.C. i D.S., vinguin com a element, com a text o com a atribut. */
    private void signes(CompasX x, double pos, String text, String signe, Element so) {
        String t = text.toLowerCase(Locale.ROOT).replaceAll("[.,;:]", "").trim();
        String salt = null;
        if (t.matches("(d ?s|dal segno)( .*)?")) salt = RepeatMarks.DS;
        else if (t.matches("(d ?c|da capo)( .*)?")) salt = RepeatMarks.DC;
        else if (so != null && so.hasAttribute("dalsegno")) salt = RepeatMarks.DS;
        else if (so != null && so.hasAttribute("dacapo")) salt = RepeatMarks.DC;
        if (salt != null) {
            if (t.contains("coda")) salt += "coda";
            else if (t.contains("fin")) salt += "fine";
            x.c.salt = salt;
            return;
        }
        if (t.matches("(to|al|alla) (the )?coda") || (t.matches("to|al|alla") && signe.equals("coda"))
                || (so != null && so.hasAttribute("tocoda"))) {
            // Al començament d'un compàs, el salt és abans de tocar-lo.
            int i = xs.indexOf(x);
            if (pos < 0.01 && i > 0) xs.get(i - 1).c.aCoda = true; else x.c.aCoda = true;
        } else if (t.equals("fine") || t.equals("fi") && so != null || (so != null && so.hasAttribute("fine"))) x.c.fine = true;
        else if (signe.equals("segno") || (so != null && so.hasAttribute("segno"))) x.c.segno = true;
        else if (signe.equals("coda") || t.equals("coda") || (so != null && so.hasAttribute("coda"))) x.c.coda = true;
    }

    private void so(Element so, CompasX x, int num, double pos, String text) {
        if (so.hasAttribute("tempo")) {
            double v = Xml.real(so.getAttribute("tempo"), 0);
            if (v > 0) canvi(x, pos).tempo = v;
        }
        if (so.hasAttribute("dynamics")) {
            Canvi c = canvi(x, pos);
            c.part = num;
            c.volum = volum(Xml.real(so.getAttribute("dynamics"), 88));
        }
        Element mi = Xml.fill(so, "midi-instrument");
        if (mi != null && Xml.fill(mi, "midi-program") != null && !instruments.containsKey(text)) {
            Canvi c = canvi(x, pos);
            c.part = num;
            c.programa = Math.max(0, Math.min(127, Xml.enter(mi, "midi-program", 1) - 1));
        }
        if (so.getParentNode().getNodeName().equals("measure")) signes(x, pos, "", "", so);
    }

    private static void barra(Element b, Compas c, TreeSet<Integer> casella) {
        for (Element e : Xml.fills(b, "ending")) {
            TreeSet<Integer> n = new TreeSet<>();
            Matcher m = Pattern.compile("\\d+").matcher(e.getAttribute("number"));
            while (m.find()) if (!m.group().equals("0") && m.group().length() < 3) n.add(Integer.parseInt(m.group()));
            if (e.getAttribute("type").equals("start")) {
                casella.clear();
                casella.addAll(n);
                c.iniciCasella = true;
            } else c.fiCasella = true;
        }
        Element r = Xml.fill(b, "repeat");
        if (r != null) {
            if (r.getAttribute("direction").equals("forward")) c.iniciRep = true;
            else c.finalRep = (int) Math.max(2, Xml.real(r.getAttribute("times"), 2));
        }
    }

    // ── Cap a columnes ──────────────────────────────────────────────────────

    /** [CA] El que hi ha vigent en un punt. */
    private static final class Estat {
        double tempo = 120;
        int clau = 0;
        char mode = 'M';
        final Map<Integer, Integer> volum = new HashMap<>(), programa = new HashMap<>();
        Estat copia() {
            Estat e = new Estat();
            e.tempo = tempo; e.clau = clau; e.mode = mode;
            e.volum.putAll(volum); e.programa.putAll(programa);
            return e;
        }
        Estat aplica(Canvi c) {
            if (c.tempo != null) tempo = c.tempo;
            if (c.clau != null) { clau = c.clau; mode = c.mode; }
            if (c.volum != null) volum.put(c.part, c.volum);
            if (c.programa != null) programa.put(c.part, c.programa);
            return this;
        }
    }

    private int col(double negres, Metre m) { return (int) Math.round(negres * m.colsNegra); }

    private void escriu(Partitura p, List<Pista> pistes) {
        Metre m = null;
        for (CompasX x : xs) if (x.metre != null) { m = x.metre; break; }
        if (m == null) m = new Metre(4, 4);
        for (CompasX x : xs) {
            if (x.metre == null) x.metre = m;
            m = x.metre;
            if (x.llarg < 1e-6) x.llarg = m.negres;
            x.c.len = Math.max(1, col(x.llarg, m));
        }
        int figuraBase = xs.get(0).metre.figura;
        // Anacrusa: el primer compàs curt s'acaba a la primera barra.
        int c = Math.max(0, xs.get(0).metre.cols() - xs.get(0).c.len);
        int fase = c;                          // columnes des de l'última barra
        Metre metre = null;
        Estat ara = null;
        Map<Integer, Map<Integer, int[]>> lligades = new HashMap<>();
        for (int i = 0; i < xs.size(); i++) {
            CompasX x = xs.get(i);
            Compas cm = x.c;
            int inici = i == 0 ? 0 : c;

            // Compàs, i barres que no cauen on el comptador es pensa
            if (!x.metre.igual(metre) || (i > 0 && fase != 0 && fase + cm.len > x.metre.cols())) {
                ScoreChange sc = p.canvi(inici);
                sc.nBeatsMeasure = x.metre.temps;
                sc.beatFigure = x.metre.figura;
                sc.nColsBeat = MidiColumnes.colsTemps(q, x.metre.figura);
                if (i > 0) fase = 0;
                metre = x.metre;
            }
            fase = (fase + cm.len) % x.metre.cols();

            // Repeticions
            TreeSet<String> obre = p.canvi(inici).repeats, tanca = p.canvi(c + cm.len).repeats;
            if (cm.iniciRep) obre.add(RepeatMarks.START);
            if (cm.segno) obre.add(RepeatMarks.SEGNO);
            if (cm.coda) obre.add(RepeatMarks.CODA);
            if (cm.iniciCasella) for (Integer n : cm.casella) obre.add(RepeatMarks.ENDING + n);
            if (cm.finalRep > 0) tanca.add(RepeatMarks.back(cm.finalRep));
            else if (cm.fiCasella) tanca.add(RepeatMarks.ENDING_STOP);
            if (cm.aCoda) tanca.add(RepeatMarks.TO_CODA);
            if (cm.fine) tanca.add(RepeatMarks.FINE);
            if (cm.salt != null) tanca.add(cm.salt);

            for (Map.Entry<Double, String> tp : x.titols.entrySet())
                p.canvi(tp.getKey() < 1e-6 ? inici : c + col(tp.getKey(), x.metre)).part = tp.getValue();

            // Tempo, tonalitat, volum i instrument
            x.canvis.sort(Comparator.comparingDouble(cv -> cv.pos));
            Estat nou = ara == null ? new Estat() : ara.copia();
            for (Canvi cv : x.canvis) if (cv.pos < 1e-6) nou.aplica(cv);
            ara = passa(p, inici, ara, nou, pistes, x.metre, figuraBase);
            for (Canvi cv : x.canvis) if (cv.pos >= 1e-6)
                ara = passa(p, c + col(cv.pos, x.metre), ara, ara.copia().aplica(cv), pistes, x.metre, figuraBase);
            for (Map.Entry<Double, String> a : x.acords.entrySet())
                if (a.getKey() <= x.llarg - 1e-6) p.acords.putIfAbsent(c + col(a.getKey(), x.metre), a.getValue());

            // Notes; una lligada és {columna, final, volum} fins que s'acaba
            for (Map.Entry<Integer, List<NotaX>> e : x.notes.entrySet()) {
                Pista t = pistes.get(e.getKey());
                Map<Integer, int[]> pendents = lligades.computeIfAbsent(e.getKey(), z -> new HashMap<>());
                List<NotaX> ns = new ArrayList<>(e.getValue());
                ns.sort(Comparator.comparingDouble(n -> n.a));
                for (NotaX n : ns) {
                    double fa = n.a * x.metre.colsNegra, fb = n.b * x.metre.colsNegra;
                    if (Math.abs(fa - Math.round(fa)) > 0.02 || Math.abs(fb - Math.round(fb)) > 0.02) arrodonides++;
                    int a = c + (int) Math.round(fa), b = Math.max(a + 1, c + (int) Math.round(fb));
                    int vel = n.vel != null ? n.vel : volum(p, t, a);
                    int[] pd = n.ve ? pendents.remove(n.pitch) : null;
                    if (pd != null && pd[1] == a) { a = pd[0]; vel = pd[2]; }
                    else if (pd != null) t.notes.add(new Nota(pd[0], pd[1] - pd[0], n.pitch, pd[2]));
                    if (n.segueix) {
                        int[] vell = pendents.put(n.pitch, new int[]{a, b, vel});
                        if (vell != null) t.notes.add(new Nota(vell[0], vell[1] - vell[0], n.pitch, vell[2]));
                    } else t.notes.add(new Nota(a, b - a, n.pitch, vel));
                    if (!n.ve) for (Map.Entry<Integer, String> l : n.lletra.entrySet()) t.lletra(l.getKey()).putIfAbsent(a, l.getValue());
                }
            }
            c += cm.len;
        }
        lligades.forEach((k, pd) -> pd.forEach((pitch, v) -> pistes.get(k).notes.add(new Nota(v[0], v[1] - v[0], pitch, v[2]))));
        p.canvis.entrySet().removeIf(e -> e.getKey() > 0 && e.getValue().isEmpty());
    }

    private int volum(Partitura p, Pista t, int col) {
        Integer v = p.vigent(col).trackVelocities.get(t.id);
        return v != null ? v : t.volum();
    }

    /** [CA] Posa a {@code col} les marques que calen per passar d'un estat a l'altre. */
    private Estat passa(Partitura p, int col, Estat a, Estat b, List<Pista> pistes, Metre m, int figuraBase) {
        int tempo = Math.max(1, (int) Math.round(b.tempo * m.colsNegra / MidiColumnes.colsTemps(q, figuraBase)));
        if (!Objects.equals(p.vigent(col).tempo, tempo)) p.canvi(col).tempo = tempo;
        if (a == null || a.clau != b.clau || a.mode != b.mode) {
            ScoreChange sc = p.canvi(col);
            sc.midiKey = Partitura.midiKey(b.clau, b.mode);
            sc.scaleMode = b.mode;
        }
        for (Map.Entry<Integer, Integer> e : b.volum.entrySet())
            if (a == null || !e.getValue().equals(a.volum.get(e.getKey())))
                p.canvi(col).trackVelocities.put(pistes.get(e.getKey()).id, e.getValue());
        for (int i = 0; i < pistes.size(); i++) {
            Pista t = pistes.get(i);
            if (t.esBateria() || t.esAcords()) continue;
            int nou = b.programa.getOrDefault(i, t.programa);
            int vell = a == null ? t.programa : a.programa.getOrDefault(i, t.programa);
            if (nou != vell) p.canvi(col).trackInstruments.put(t.id, nou);
        }
        return b.copia();
    }

    /** [CA] Una cel·la només pot tenir una nota per pista: les que es trepitgen es retallen o es fonen. */
    private static void neteja(Pista t) {
        t.notes.sort(Comparator.comparingInt((Nota n) -> n.pitch).thenComparingInt(n -> n.col).thenComparingInt(n -> -n.len));
        List<Nota> r = new ArrayList<>();
        for (Nota n : t.notes) {
            Nota u = r.isEmpty() ? null : r.get(r.size() - 1);
            if (u != null && u.pitch == n.pitch && u.fi() > n.col) {
                if (u.col == n.col) continue;
                r.set(r.size() - 1, new Nota(u.col, n.col - u.col, u.pitch, u.vel));
            }
            r.add(n);
        }
        r.sort(Comparator.comparingInt((Nota n) -> n.col).thenComparingInt(n -> n.pitch));
        t.notes.clear();
        t.notes.addAll(r);
    }
}
