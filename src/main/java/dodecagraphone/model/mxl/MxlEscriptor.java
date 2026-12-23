package dodecagraphone.model.mxl;

import dodecagraphone.model.InstrumentRange;
import dodecagraphone.model.RepeatMarks;
import dodecagraphone.model.ToneRange;
import dodecagraphone.model.component.MyGridScore.ScoreChange;
import dodecagraphone.model.mxl.Partitura.Nota;
import dodecagraphone.model.mxl.Partitura.Pista;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * [CA] Escriu una {@link Partitura} en MusicXML, amb els signes de repetició. Cada
 * pista és un instrument; els acords van com a {@code <harmony>} a la primera; les
 * alçades són les escrites, amb {@code <transpose>} per a l'octava de l'instrument.
 * El que només entén DoDeReBu (patró de notes, pistes amagades…) va als camps
 * {@code <miscellaneous>}, que el MuseScore conserva en tornar a exportar.
 * <p>
 * Els D.C. i D.S. van <b>només com a text</b>, sense {@code <sound>}: és com el
 * MuseScore en treu el tipus bo («al Fine», «al Coda»); amb l'atribut els llegeix
 * tots com a salts fins al final.
 * <p>
 * [EN] Writes a {@link Partitura} as MusicXML with its repeat signs.
 */
public final class MxlEscriptor {

    static final String CAMP = "doderebu.";
    static final String ELISIO = "\u203F";

    private final Partitura p;
    private final StringBuilder x = new StringBuilder();
    private final List<Pista> parts = new ArrayList<>();
    private List<Compas> compassos;
    /** [CA] Síl·labes sense nota a sota, que el format no pot portar. / [EN] Syllables with no note. */
    public int lletraPerduda = 0;

    public MxlEscriptor(Partitura p) { this.p = p; }

    /** [CA] Desa un {@code .mxl} (comprimit). / [EN] Saves a compressed {@code .mxl}. */
    public void desa(File f) throws IOException {
        byte[] cos = xml().getBytes(StandardCharsets.UTF_8);
        byte[] mime = "application/vnd.recordare.musicxml".getBytes(StandardCharsets.US_ASCII);
        try (OutputStream o = Files.newOutputStream(f.toPath()); ZipOutputStream z = new ZipOutputStream(o)) {
            ZipEntry e = new ZipEntry("mimetype");
            CRC32 crc = new CRC32();
            crc.update(mime);
            e.setMethod(ZipEntry.STORED);
            e.setSize(mime.length);
            e.setCrc(crc.getValue());
            z.putNextEntry(e);
            z.write(mime);
            z.putNextEntry(new ZipEntry("META-INF/container.xml"));
            z.write(("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<container><rootfiles><rootfile full-path=\"score.musicxml\""
                    + " media-type=\"application/vnd.recordare.musicxml+xml\"/></rootfiles></container>\n").getBytes(StandardCharsets.UTF_8));
            z.putNextEntry(new ZipEntry("score.musicxml"));
            z.write(cos);
            z.closeEntry();
        }
    }

    private int nominal(int col) {
        ScoreChange v = p.vigent(col);
        return v.nBeatsMeasure * MidiColumnes.colsTemps(p.q, v.beatFigure);
    }

    /** [CA] Una columna com a unitats de 1/24 de negra dins del seu compàs. */
    private int u(Compas c, int col) {
        int cn = MidiColumnes.colsNegra(p.q, p.vigent(c.inici).beatFigure);
        return (int) Math.round((double) (col - c.inici) * Figures.NEGRA / cn);
    }

    /** [CA] El document MusicXML. / [EN] The MusicXML document. */
    public String xml() {
        for (Pista t : p.pistes) if (!t.notes.isEmpty()) parts.add(t);
        if (parts.stream().allMatch(Pista::esAcords)) {
            Pista t = new Pista();
            t.nom = "Track 1";
            parts.add(0, t);
        }
        compassos = p.compassos();
        int ini = compassos.get(0).inici;

        x.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!DOCTYPE score-partwise PUBLIC \"-//Recordare//DTD MusicXML 4.0 Partwise//EN\" "
                + "\"http://www.musicxml.org/dtds/partwise.dtd\">\n<score-partwise version=\"4.0\">\n");
        x.append("<work><work-title>").append(Xml.esc(p.titol)).append("</work-title></work>\n<identification>");
        if (!p.autor.isBlank()) x.append("<creator type=\"composer\">").append(Xml.esc(p.autor)).append("</creator>");
        x.append("<encoding><software>DoDeReBu</software></encoding><miscellaneous>\n");
        camps();
        x.append("</miscellaneous></identification>\n<part-list>\n");
        for (int i = 0; i < parts.size(); i++) capPart(i);
        x.append("</part-list>\n");
        int primera = 0;
        while (primera < parts.size() - 1 && (parts.get(primera).esBateria() || parts.get(primera).esAcords())) primera++;
        for (int i = 0; i < parts.size(); i++) part(i, i == primera, ini);
        return x.append("</score-partwise>\n").toString();
    }

    // ── Dades només de DoDeReBu ─────────────────────────────────────────────

    private void camp(String nom, String valor) {
        x.append("<miscellaneous-field name=\"").append(CAMP).append(nom).append("\">").append(Xml.esc(valor)).append("</miscellaneous-field>\n");
    }

    private void camps() {
        camp("versio", "1");
        Integer nm = p.vigent(0).nMeasuresCam;
        if (nm != null) camp("compassosPerPantalla", "" + nm);
        for (int i = 0; i < p.ajustos.size(); i++) {
            String a = p.ajustos.get(i);
            int k = a.indexOf('=');
            camp("ajust." + a.substring(0, k), a.substring(k + 1));
        }
        for (Pista t : p.pistes) {
            int part = parts.indexOf(t);
            if (part < 0 && !t.esAcords() && !t.esBateria()) continue;
            StringBuilder sb = new StringBuilder("part=" + part + "&id=" + t.id + "&programa=" + t.programa + "&nom=" + codi(t.nom));
            for (Map.Entry<String, String> d : t.dades.entrySet()) {
                if (List.of("nNotes", "canals", "currentChannel", "deleted").contains(d.getKey())) continue;
                sb.append("&").append(d.getKey()).append("=").append(codi(d.getValue()));
            }
            camp("pista." + t.id, sb.toString());
        }
        int n = 0;
        for (String a : new TreeSet<>(p.acords.values())) if (!AcordsMxl.teNotes(a)) camp("text." + n++, a);
        TreeSet<Integer> progs = new TreeSet<>();
        for (ScoreChange c : p.canvis.values()) progs.addAll(c.trackInstruments.values());
        for (Pista t : parts) progs.add(t.programa);
        for (Integer pr : progs) camp("instrument." + pr, InstrumentRange.getShortName(pr));
    }

    private static String codi(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    // ── Instruments ─────────────────────────────────────────────────────────

    private int octaves(Pista t) {
        if (t.esBateria()) return 0;
        return -InstrumentRange.calcDisplayOffset(t.programa, ToneRange.getLowestMidi(), ToneRange.getHighestMidi()) / 12;
    }

    private void capPart(int i) {
        Pista t = parts.get(i);
        String id = "P" + (i + 1);
        String nom = t.nom.isBlank() ? InstrumentRange.getGmName(t.programa) : t.nom;
        x.append("<score-part id=\"").append(id).append("\"><part-name>").append(Xml.esc(nom)).append("</part-name>");
        String volum = String.format(Locale.ROOT, "%.4f", (t.volum() < 0 ? 100 : t.volum()) / 1.27);
        if (t.esBateria()) {
            TreeSet<Integer> usats = new TreeSet<>();
            for (Nota n : t.notes) usats.add(n.pitch);
            for (Integer d : usats) x.append("<score-instrument id=\"").append(id).append("-I").append(d + 1)
                    .append("\"><instrument-name>").append(Percussio.nom(d)).append("</instrument-name></score-instrument>");
            for (Integer d : usats) x.append("<midi-instrument id=\"").append(id).append("-I").append(d + 1)
                    .append("\"><midi-channel>10</midi-channel><midi-program>1</midi-program><midi-unpitched>").append(d + 1)
                    .append("</midi-unpitched><volume>").append(volum).append("</volume></midi-instrument>");
        } else {
            x.append("<score-instrument id=\"").append(id).append("-I1\"><instrument-name>").append(Xml.esc(InstrumentRange.getGmName(t.programa)))
                    .append("</instrument-name></score-instrument><midi-instrument id=\"").append(id).append("-I1\"><midi-channel>")
                    .append(t.canal + 1).append("</midi-channel><midi-program>").append(t.programa + 1).append("</midi-program><volume>")
                    .append(volum).append("</volume></midi-instrument>");
        }
        x.append("</score-part>\n");
    }

    // ── Compassos ───────────────────────────────────────────────────────────

    /** [CA] Un tros de nota dins d'un compàs. */
    private static final class Tros {
        final Nota n;
        int a, b;
        boolean ve, segueix;
        Tros(Nota n, int a, int b, boolean ve, boolean segueix) { this.n = n; this.a = a; this.b = b; this.ve = ve; this.segueix = segueix; }
    }

    /** [CA] Coses que s'escriuen entre notes, amb la seva posició. {@code %OFF%} és el lloc del desplaçament. */
    private void afegeix(TreeMap<Integer, StringBuilder> m, int pos, String xml) {
        m.computeIfAbsent(pos, k -> new StringBuilder()).append(xml);
    }

    private static final String OFF = "%OFF%";

    private static String direccio(String lloc, String tipus, String so) {
        return "<direction placement=\"" + lloc + "\"><direction-type>" + tipus + "</direction-type>" + OFF
                + (so.isEmpty() ? "" : "<sound " + so + "/>") + "</direction>\n";
    }

    /** [CA] El títol d'una part: la marca d'assaig del MuseScore. / [EN] A section title: a rehearsal mark. */
    private static String titolDePart(String t) {
        return direccio("above", "<rehearsal enclosure=\"square\">" + Xml.esc(t) + "</rehearsal>", "");
    }

    private static String paraules(String t) { return "<words>" + Xml.esc(t) + "</words>"; }

    private void part(int num, boolean primera, int ini) {
        Pista t = parts.get(num);
        String id = "P" + (num + 1);
        int oct = octaves(t);
        Map<Integer, List<String[]>> lletra = lletra(t);
        x.append("<part id=\"").append(id).append("\">\n");
        ScoreChange abans = null;            // el que diu la partitura escrita fins aquí
        int numero = ini > 0 ? 0 : 1, sub = 0, nomRest = 0;
        for (int i = 0; i < compassos.size(); i++) {
            Compas c = compassos.get(i);
            int s = c.inici, e = s + c.len;
            ScoreChange v = p.vigent(s);
            int fifths = ToneRange.getKeySignatureIndex(v.midiKey, v.scaleMode);
            boolean partit = c.len < nominal(s);
            boolean continua = nomRest > 0 && partit;
            if (i > 0 && !continua) { numero++; sub = 0; }
            if (continua) sub++;
            nomRest = continua ? nomRest - c.len : partit && !(i == 0 && ini > 0) ? nominal(s) - c.len : 0;
            x.append("<measure number=\"").append(continua ? "X" + numero + "-" + sub : "" + numero).append("\"")
                    .append(partit ? " implicit=\"yes\"" : "").append(">\n");
            if (c.iniciRep || c.iniciCasella) {
                x.append("<barline location=\"left\">");
                if (c.iniciRep) x.append("<bar-style>heavy-light</bar-style>");
                if (c.iniciCasella) x.append("<ending number=\"").append(numeros(c)).append("\" type=\"start\">").append(numeros(c).replace(",", ", ")).append(".</ending>");
                if (c.iniciRep) x.append("<repeat direction=\"forward\"/>");
                x.append("</barline>\n");
            }
            boolean clau = abans == null || !Objects.equals(abans.midiKey, v.midiKey) || !Objects.equals(abans.scaleMode, v.scaleMode);
            boolean compas = abans == null || !Objects.equals(abans.nBeatsMeasure, v.nBeatsMeasure) || !Objects.equals(abans.beatFigure, v.beatFigure);
            if (clau || compas) {
                x.append("<attributes>");
                if (abans == null) x.append("<divisions>").append(Figures.NEGRA).append("</divisions>");
                if (clau) x.append(tonalitat(v));
                if (compas) x.append("<time><beats>").append(v.beatFigure == 8 ? v.nBeatsMeasure * 3 : v.nBeatsMeasure)
                        .append("</beats><beat-type>").append(v.beatFigure).append("</beat-type></time>");
                if (abans == null) {
                    x.append(clef(t, oct));
                    if (oct != 0) x.append("<transpose><diatonic>0</diatonic><chromatic>0</chromatic><octave-change>").append(oct).append("</octave-change></transpose>");
                }
                x.append("</attributes>\n");
            }

            // Marques i acords, per posició
            TreeMap<Integer, StringBuilder> marques = new TreeMap<>();
            if (primera && c.segno) afegeix(marques, 0, direccio("above", "<segno/>", "segno=\"segno\""));
            if (primera && c.coda) afegeix(marques, 0, direccio("above", "<coda/>", "coda=\"coda\""));
            if (primera) {
                String tp = i == 0 ? p.partInicial(s) : p.canvis.containsKey(s) ? p.canvis.get(s).part : null;
                if (tp != null) afegeix(marques, 0, titolDePart(tp));
            }
            marquesDe(marques, t, primera, 0, abans, v);
            ScoreChange cur = v;
            for (Integer col : p.canvis.subMap(s, false, e, false).keySet()) {
                ScoreChange nou = p.vigent(col);
                if (primera && p.canvis.get(col).part != null) afegeix(marques, u(c, col), titolDePart(p.canvis.get(col).part));
                marquesDe(marques, t, primera, u(c, col), cur, nou);
                if (!Objects.equals(nou.midiKey, cur.midiKey) || !Objects.equals(nou.scaleMode, cur.scaleMode))
                    afegeix(marques, u(c, col), "<attributes>" + tonalitat(nou) + "</attributes>\n");
                cur = nou;
            }
            abans = cur;
            if (primera) for (Map.Entry<Integer, String> a : p.acords.subMap(s, true, e, false).entrySet()) {
                int pos = u(c, a.getKey());
                if (AcordsMxl.teNotes(a.getValue())) afegeix(marques, pos, AcordsMxl.aXml(a.getValue(), fifths, 0).replace("</harmony>", OFF + "</harmony>"));
                else if (!a.getValue().isBlank()) afegeix(marques, pos, direccio("above", paraules(a.getValue()), ""));
            }
            notes(t, id, c, oct, fifths, v.beatFigure == 8, marques, lletra.getOrDefault(i, List.of()), v);

            if (primera) {
                if (c.aCoda) x.append(direccio("above", paraules("To Coda"), "tocoda=\"coda\"").replace(OFF, ""));
                if (c.fine) x.append(direccio("above", paraules("Fine"), "fine=\"yes\"").replace(OFF, ""));
                if (c.salt != null) x.append(direccio("above", paraules(RepeatMarks.label(c.salt)), "").replace(OFF, ""));
            }
            boolean ultim = i == compassos.size() - 1;
            boolean doble = c.fine || c.salt != null;
            if (c.finalRep > 0 || c.fiCasella || ultim || doble) {
                x.append("<barline location=\"right\"><bar-style>").append(c.finalRep > 0 || ultim ? "light-heavy" : doble ? "light-light" : "regular").append("</bar-style>");
                if (c.fiCasella) x.append("<ending number=\"").append(numeros(c)).append("\" type=\"").append(c.finalRep > 0 ? "stop" : "discontinue").append("\"/>");
                if (c.finalRep > 0) x.append("<repeat direction=\"backward\"").append(c.finalRep > 2 ? " times=\"" + c.finalRep + "\"" : "").append("/>");
                x.append("</barline>\n");
            }
            x.append("</measure>\n");
        }
        x.append("</part>\n");
    }

    private static String numeros(Compas c) {
        return c.casella.toString().replaceAll("[\\[\\] ]", "");
    }

    private static String tonalitat(ScoreChange v) {
        return "<key><fifths>" + ToneRange.getKeySignatureIndex(v.midiKey, v.scaleMode) + "</fifths><mode>"
                + (v.scaleMode == 'M' ? "major" : "minor") + "</mode></key>";
    }

    private String clef(Pista t, int oct) {
        if (t.esBateria()) return "<clef><sign>percussion</sign></clef>";
        double suma = 0;
        for (Nota n : t.notes) suma += n.pitch - 12 * oct;
        return !t.notes.isEmpty() && suma / t.notes.size() < 57 ? "<clef><sign>F</sign><line>4</line></clef>"
                : "<clef><sign>G</sign><line>2</line></clef>";
    }

    /** [CA] Tempo, volum i instrument que canvien entre dos estats. / [EN] Tempo, volume and instrument changes. */
    private void marquesDe(TreeMap<Integer, StringBuilder> m, Pista t, boolean primera, int pos, ScoreChange a, ScoreChange b) {
        if (primera && (a == null || !Objects.equals(a.tempo, b.tempo) || !Objects.equals(a.beatFigure, b.beatFigure))) {
            double negra = (double) MidiColumnes.colsTemps(p.q, p.vigent(0).beatFigure) * b.tempo / MidiColumnes.colsNegra(p.q, b.beatFigure);
            boolean punt = b.beatFigure == 8;
            double temps = punt ? negra / 1.5 : b.beatFigure == 2 ? negra / 2 : negra;
            afegeix(m, pos, direccio("above", "<metronome parentheses=\"no\"><beat-unit>" + (b.beatFigure == 2 ? "half" : "quarter") + "</beat-unit>"
                    + (punt ? "<beat-unit-dot/>" : "") + "<per-minute>" + num(temps) + "</per-minute></metronome>", "tempo=\"" + num(negra) + "\""));
        }
        if (t.esAcords()) return;
        Integer vol = b.trackVelocities.get(t.id);
        if (vol != null && (a == null || !vol.equals(a.trackVelocities.get(t.id))))
            afegeix(m, pos, direccio("below", "<dynamics><" + matis(vol) + "/></dynamics>", "dynamics=\"" + num(vol / 0.9) + "\""));
        Integer ins = b.trackInstruments.get(t.id);
        Integer insA = a == null ? null : a.trackInstruments.get(t.id);
        if (ins != null && !ins.equals(insA)) afegeix(m, pos, direccio("above", paraules(InstrumentRange.getShortName(ins)), ""));
    }

    /** [CA] El matís, amb els mateixos llindars que el carril de marques. / [EN] The dynamic, as in the marks lane. */
    static String matis(int v) {
        return v < 41 ? "pp" : v < 57 ? "p" : v < 72 ? "mp" : v < 88 ? "mf" : v < 104 ? "f" : "ff";
    }

    private static String num(double d) {
        String s = String.format(Locale.ROOT, "%.4f", d);
        return s.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ── Notes ───────────────────────────────────────────────────────────────

    private void notes(Pista t, String id, Compas c, int oct, int fifths, boolean compost,
            TreeMap<Integer, StringBuilder> marques, List<String[]> lletra, ScoreChange v) {
        int s = c.inici, e = s + c.len, llarg = u(c, e);
        List<Tros> trossos = new ArrayList<>();
        for (Nota n : t.notes) {
            if (n.fi() <= s || n.col >= e) continue;
            int a = u(c, Math.max(s, n.col)), b = u(c, Math.min(e, n.fi()));
            if (b > a) trossos.add(new Tros(n, a, b, n.col < s, n.fi() > e));
        }
        List<List<List<Tros>>> veus = veus(trossos);
        for (int k = 0; k < veus.size(); k++) {
            if (k > 0) x.append("<backup><duration>").append(llarg).append("</duration></backup>\n");
            veu(t, id, k, veus.get(k), llarg, oct, fifths, compost, k == 0 ? marques : new TreeMap<>(), lletra, s, c, v);
        }
    }

    /** [CA] Reparteix els trossos en veus: cada veu, una llista d'acords que no se solapen. */
    private static List<List<List<Tros>>> veus(List<Tros> trossos) {
        TreeMap<Integer, TreeMap<Integer, List<Tros>>> grups = new TreeMap<>();
        for (Tros t : trossos) grups.computeIfAbsent(t.a, k -> new TreeMap<>()).computeIfAbsent(-t.b, k -> new ArrayList<>()).add(t);
        List<List<List<Tros>>> r = new ArrayList<>();
        r.add(new ArrayList<>());
        for (TreeMap<Integer, List<Tros>> g : grups.values()) for (List<Tros> acord : g.values()) {
            List<List<Tros>> lliure = null;
            for (List<List<Tros>> veu : r)
                if (veu.isEmpty() || veu.get(veu.size() - 1).get(0).b <= acord.get(0).a) { lliure = veu; break; }
            if (lliure == null) r.add(lliure = new ArrayList<>());
            lliure.add(acord);
        }
        if (r.size() <= 4) return r;
        // Més de quatre veus no hi caben en un pentagrama: una de sola, tallant i lligant.
        TreeSet<Integer> talls = new TreeSet<>();
        for (Tros t : trossos) { talls.add(t.a); talls.add(t.b); }
        List<List<Tros>> una = new ArrayList<>();
        Integer a = null;
        for (Integer b : talls) {
            if (a != null) {
                List<Tros> acord = new ArrayList<>();
                for (Tros t : trossos) if (t.a <= a && t.b >= b) acord.add(new Tros(t.n, a, b, t.ve || t.a < a, t.segueix || t.b > b));
                if (!acord.isEmpty()) una.add(acord);
            }
            a = b;
        }
        r.clear();
        r.add(una);
        return r;
    }

    private void veu(Pista t, String id, int num, List<List<Tros>> acords, int llarg, int oct, int fifths, boolean compost,
            TreeMap<Integer, StringBuilder> marques, List<String[]> lletra, int inici, Compas c, ScoreChange v) {
        if (acords.isEmpty() && marques.headMap(1).size() == marques.size()) {
            marques.values().forEach(m -> x.append(m.toString().replace(OFF, "")));
            x.append("<note><rest measure=\"yes\"/><duration>").append(llarg).append("</duration><voice>1</voice></note>\n");
            return;
        }
        List<Integer> limits = new ArrayList<>(List.of(0));
        List<List<Tros>> events = new ArrayList<>();
        int pos = 0;
        for (List<Tros> a : acords) {
            silenci(limits, events, pos, a.get(0).a, marques);
            pos = a.get(0).b;
            limits.add(pos);
            events.add(a);
        }
        silenci(limits, events, pos, llarg, marques);
        List<Figures.Figura> fs = Figures.reparteix(limits.stream().mapToInt(Integer::intValue).toArray(), compost);
        for (Figures.Figura f : fs) {
            for (Map.Entry<Integer, StringBuilder> m : marques.subMap(f.inici, true, f.fi(), false).entrySet()) {
                int off = m.getKey() - f.inici;
                x.append(m.getValue().toString().replace(OFF, off == 0 ? "" : "<offset>" + off + "</offset>"));
            }
            List<Tros> a = events.get(f.event);
            if (a == null) {
                if (num > 0 && !f.treset) x.append("<forward><duration>").append(f.dur).append("</duration></forward>\n");
                else x.append("<note><rest/>").append(figura(f, num, null)).append("</note>\n");
                continue;
            }
            for (int k = 0; k < a.size(); k++) {
                Tros n = a.get(k);
                boolean cap = f.inici == n.a && !n.ve;
                boolean ve = n.ve || f.inici > n.a, segueix = n.segueix || f.fi() < n.b;
                Integer volum = v.trackVelocities.get(t.id);
                int vol = volum != null ? volum : t.volum();
                Integer mig = p.vigent(n.n.col).trackVelocities.get(t.id);
                if (mig != null) vol = mig;
                x.append("<note").append(cap && n.n.vel != vol ? " dynamics=\"" + num(n.n.vel / 0.9) + "\"" : "").append(">");
                if (k > 0) x.append("<chord/>");
                StringBuilder ins = new StringBuilder();
                if (t.esBateria()) {
                    x.append("<unpitched>").append(Percussio.lloc(n.n.pitch)).append("</unpitched>");
                    ins.append("<instrument id=\"").append(id).append("-I").append(n.n.pitch + 1).append("\"/>");
                } else x.append("<pitch>").append(Alcades.xml(n.n.pitch - 12 * oct, fifths)).append("</pitch>");
                String lligam = (ve ? "<tie type=\"stop\"/>" : "") + (segueix ? "<tie type=\"start\"/>" : "");
                x.append(figura(f, num, new String[]{lligam + ins, lligam.replace("<tie ", "<tied "),
                    t.esBateria() ? Percussio.cap(n.n.pitch) : ""}));
                if (cap && k == 0) for (String[] l : lletra) {
                    if (l[4] == null && Integer.parseInt(l[0]) == n.n.col - inici) {
                        x.append("<lyric number=\"").append(l[1]).append("\"><syllabic>").append(l[2]).append("</syllabic><text>")
                                .append(Xml.esc(l[3])).append("</text></lyric>");
                        l[4] = "";                       // ja és escrita: una altra veu no la repeteix
                    }
                }
                x.append("</note>\n");
            }
        }
    }

    /** [CA] Afegeix un silenci, partit on hi hagi una marca o un acord a dins. */
    private static void silenci(List<Integer> limits, List<List<Tros>> events, int a, int b, TreeMap<Integer, StringBuilder> marques) {
        if (b <= a) return;
        for (Integer m : marques.subMap(a, false, b, false).keySet()) { limits.add(m); events.add(null); }
        limits.add(b);
        events.add(null);
    }

    /** @param nota lligadures i instrument, lligadures dibuixades, cap de nota; null en un silenci */
    private static String figura(Figures.Figura f, int veu, String[] nota) {
        StringBuilder s = new StringBuilder("<duration>").append(f.dur).append("</duration>");
        if (nota != null) s.append(nota[0]);
        s.append("<voice>").append(veu + 1).append("</voice><type>").append(f.tipus).append("</type>");
        for (int i = 0; i < f.punts; i++) s.append("<dot/>");
        if (f.treset) s.append("<time-modification><actual-notes>3</actual-notes><normal-notes>2</normal-notes></time-modification>");
        if (nota != null) s.append(nota[2]);
        String nots = (nota != null ? nota[1] : "")
                + (f.obreTreset ? "<tuplet type=\"start\" bracket=\"yes\"/>" : "") + (f.tancaTreset ? "<tuplet type=\"stop\"/>" : "");
        if (!nots.isEmpty()) s.append("<notations>").append(nots).append("</notations>");
        return s.toString();
    }

    // ── Lletra ──────────────────────────────────────────────────────────────

    /** [CA] Per a cada compàs, {columna relativa, estrofa, syllabic, text, null}. */
    private Map<Integer, List<String[]>> lletra(Pista t) {
        Map<Integer, List<String[]>> r = new HashMap<>();
        TreeSet<Integer> caps = new TreeSet<>();
        for (Nota n : t.notes) caps.add(n.col);
        for (Map.Entry<Integer, TreeMap<Integer, String>> es : t.estrofes.entrySet()) {
            boolean oberta = false;
            int i = 0;
            for (Map.Entry<Integer, String> s : es.getValue().entrySet()) {
                if (!caps.contains(s.getKey())) { lletraPerduda++; continue; }
                while (i < compassos.size() - 1 && compassos.get(i).fi() <= s.getKey()) i++;
                String text = s.getValue();
                boolean guio = text.length() > 1 && text.endsWith("-");
                if (guio) text = text.substring(0, text.length() - 1);
                r.computeIfAbsent(i, z -> new ArrayList<>()).add(new String[]{"" + (s.getKey() - compassos.get(i).inici), "" + es.getKey(),
                    guio ? (oberta ? "middle" : "begin") : oberta ? "end" : "single", text.replace("_", ELISIO), null});
                oberta = guio;
            }
        }
        return r;
    }
}
