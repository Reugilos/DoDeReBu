package dodecagraphone.model.mxl;

import dodecagraphone.model.component.MyGridScore.ScoreChange;
import dodecagraphone.model.mxl.Partitura.Nota;
import dodecagraphone.model.mxl.Partitura.Pista;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;

/**
 * [CA] Proves del MusicXML i de les repeticions, sense interfície. Des de l'arrel:
 * {@code java -cp "target/classes;target/libs/*;<classes de prova>" dodecagraphone.model.mxl.MxlTest [fitxers…]}.
 * Sense arguments, passa per {@code SongsInBooklet}. Si el primer és {@code -o carpeta}, hi deixa els MusicXML.
 * <p>
 * [EN] Tests for MusicXML and repeats, with no UI.
 */
public class MxlTest {

    static int bones = 0, dolentes = 0;

    static void comprova(String que, String a, String b) {
        if (a.equals(b)) { bones++; return; }
        dolentes++;
        int i = 0;
        while (i < a.length() && i < b.length() && a.charAt(i) == b.charAt(i)) i++;
        System.out.println("MALAMENT " + que + "\n   esperat: …" + a.substring(Math.max(0, i - 60), Math.min(a.length(), i + 120)).replace('\n', ' ')
                + "\n   surt:    …" + b.substring(Math.max(0, i - 60), Math.min(b.length(), i + 120)).replace('\n', ' '));
    }

    /** Tot el que importa d'una partitura, en text. Sense la lletra, tampoc els títols de les parts:
     *  són el que canvia en plegar. */
    static String text(Partitura p, boolean lletra) {
        StringBuilder s = new StringBuilder(p.titol + "|" + p.autor + "\n");
        List<Pista> ps = new ArrayList<>(p.pistes);
        ps.sort((a, b) -> a.id - b.id);
        for (Pista t : ps) {
            if (t.esAcords()) continue;
            List<String> n = new ArrayList<>();
            for (Nota x : t.notes) n.add(String.format("%06d %s", x.col, x));
            java.util.Collections.sort(n);
            if (n.isEmpty()) continue;
            s.append(t.id).append(' ').append(t.nom).append(" pr").append(t.esBateria() ? 0 : t.programa).append(n).append('\n');
            if (lletra) for (Map.Entry<Integer, TreeMap<Integer, String>> e : t.estrofes.entrySet())
                if (!e.getValue().isEmpty()) s.append("  v").append(e.getKey()).append(e.getValue()).append('\n');
        }
        s.append(p.acords).append('\n').append(p.barres(Math.max(1, p.fiContingut()))).append('\n');
        String abans = "";
        for (Integer c : p.canvis.keySet()) {
            ScoreChange v = p.vigent(c);
            if (v.midiKey != null) v.midiKey = v.midiKey % 12;
            v.nColsBeat = null; v.nColsQuarter = null; v.nMeasuresCam = null; v.colInBeatPhase = null; v.measurePhase = null;
            for (Pista t : p.pistes) {
                v.trackVelocities.putIfAbsent(t.id, t.volum() < 0 ? 100 : t.volum());
                if (!t.esBateria() && !t.esAcords()) v.trackInstruments.putIfAbsent(t.id, t.programa);
                if (t.notes.isEmpty() || t.esAcords()) { v.trackVelocities.remove(t.id); v.trackInstruments.remove(t.id); }
                if (t.esBateria()) v.trackInstruments.remove(t.id);
            }
            String tp = lletra ? p.canvis.get(c).part : null;
            String x = v.toMeta(0) + p.canvis.get(c).repeats + (tp == null ? "" : tp);
            if (!x.equals(abans)) s.append(c).append(' ').append(x).append('\n');
            abans = v.toMeta(0) + "[]";
        }
        return s.toString();
    }

    static Partitura copia(Partitura p) throws Exception { return Partitura.deSequencia(p.aSequencia(), p.q); }

    static Partitura mxl(Partitura p, File on) throws Exception {
        File f = on != null ? on : File.createTempFile("mxltest", ".mxl");
        new MxlEscriptor(p).desa(f);
        Partitura r = new MxlLector(p.q, 100).llegeix(f);
        if (on == null) f.delete();
        return r;
    }

    /** Aplica un plec, com farà l'aplicació. */
    static Partitura plega(Partitura o, Detector.Plec d) throws Exception {
        Partitura p = copia(o);
        for (int[] s : d.sobren) {
            int a = s[0], n = s[1];
            for (Pista t : p.pistes) {
                List<Nota> ns = new ArrayList<>();
                for (Nota x : t.notes) if (x.col < a) ns.add(x); else if (x.col >= a + n) ns.add(new Nota(x.col - n, x.len, x.pitch, x.vel));
                t.notes.clear();
                t.notes.addAll(ns);
                treu(t.lletra(1), a, n);
            }
            treu(p.acords, a, n);
            treu(p.canvis, a, n);
        }
        for (Map.Entry<Integer, TreeSet<String>> e : d.marques.entrySet()) p.canvi(e.getKey()).repeats.addAll(e.getValue());
        d.titols.forEach((c, t) -> p.canvi(c).part = t.replace(Detector.INTRO, "Intro"));
        d.lletra.forEach((t, es) -> es.forEach((v, l) -> p.pista(t).lletra(v).putAll(l)));
        return p;
    }

    static <T> void treu(TreeMap<Integer, T> m, int a, int n) {
        TreeMap<Integer, T> r = new TreeMap<>();
        m.forEach((k, v) -> { if (k < a) r.put(k, v); else if (k >= a + n) r.put(k - n, v); });
        m.clear();
        m.putAll(r);
    }

    static void fitxer(File f, File sortida) throws Exception {
        String nom = f.getName();
        Partitura p = Partitura.deSequencia(MidiSystem.getSequence(f), 24);
        for (Pista t : p.pistes) t.lletra(1).keySet().retainAll(caps(t));
        comprova(nom + ": MIDI", text(p, true), text(copia(p), true));
        comprova(nom + ": MXL", text(p, true), text(mxl(p, sortida == null ? null : new File(sortida, nom.replaceAll("\\.ddcgr.*", "") + ".mxl")), true));
        Detector.Plec d = Detector.busca(p);
        String marques = "";
        if (d != null) {
            Partitura g = plega(p, d);
            comprova(nom + ": desplegar el que s'ha plegat", text(p, false), text(g.desplega(), false));
            comprova(nom + ": MXL plegat", text(g, true), text(mxl(g, sortida == null ? null : new File(sortida, nom.replaceAll("\\.ddcgr.*", "") + "_plegat.mxl")), true));
            midiPlegat(nom, g);
            marques = " " + d.compassosAbans + "→" + d.compassosDespres + " " + d.marques + " " + d.titols.toString().replace("\0", "") + " estrofes " + (d.lletra.isEmpty() ? "1" : d.lletra.values().iterator().next().keySet());
        }
        System.out.println(nom + marques);
    }

    static TreeSet<Integer> caps(Pista t) {
        TreeSet<Integer> r = new TreeSet<>();
        for (Nota n : t.notes) r.add(n.col);
        return r;
    }

    static void midiPlegat(String nom, Partitura g) throws Exception {
        Sequence s = MidiPlegat.perDesar(g.aSequencia(), g.q);
        comprova(nom + ": el MIDI porta la música desplegada", text(g.desplega(), false), text(Partitura.deSequencia(s, g.q), false));
        comprova(nom + ": títols desplegats", titols(g.desplega()), titols(Partitura.deSequencia(s, g.q)));
        comprova(nom + ": títols com a marcadors", titols(g.desplega()), marcadors(s, g.q));
        comprova(nom + ": el MIDI es reobre plegat", text(g, true), text(Partitura.deSequencia(MidiPlegat.obre(s), g.q), true));
    }

    static String titols(Partitura p) {
        TreeMap<Integer, String> r = new TreeMap<>();
        p.canvis.forEach((c, x) -> { if (x.part != null) r.put(c, x.part); });
        return r.toString();
    }

    static String marcadors(Sequence s, int q) throws Exception {
        MidiColumnes mc = MidiColumnes.normalitza(s, q);
        TreeMap<Integer, String> r = new TreeMap<>();
        javax.sound.midi.Track t = mc.seq.getTracks()[0];
        for (int i = 0; i < t.size(); i++) if (t.get(i).getMessage() instanceof javax.sound.midi.MetaMessage) {
            javax.sound.midi.MetaMessage m = (javax.sound.midi.MetaMessage) t.get(i).getMessage();
            if (m.getType() == 0x06) r.put(mc.col(t.get(i).getTick()), MidiColumnes.text(m));
        }
        return r.toString();
    }

    /** Els títols de les parts, els marcadors d'altres programes i els accents. */
    static void parts() throws Exception {
        Partitura p = feta("abcd", 0, "start", 2, "back");
        p.canvi(0).part = "A";
        p.canvi(2 * 96).part = "Pont";
        comprova("títols en desplegar", "{0=A, 192=A, 384=Pont}", titols(p.desplega()));
        comprova("títols al MXL", text(p, true), text(mxl(p, null), true));
        midiPlegat("títols", p);
        ScoreChange sol = new ScoreChange();
        sol.part = "A";
        comprova("un títol no és cap repetició", "false", "" + Repeticions.nHiHa(Map.of(0, sol)));
        comprova("separador i espais", "a:b c", ScoreChange.netejaPart(" a::b \n c "));
        // Un MIDI d'un altre programa: marcadors i títol en Latin-1
        Sequence s = new Sequence(Sequence.PPQ, 480);
        javax.sound.midi.Track t = s.createTrack();
        byte[] nom = "A M\u00ed Qu\u00e9".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        t.add(new javax.sound.midi.MidiEvent(new javax.sound.midi.MetaMessage(0x03, nom, nom.length), 0));
        t.add(new javax.sound.midi.MidiEvent(MidiColumnes.meta(0x06, "Intro"), 0));
        t.add(new javax.sound.midi.MidiEvent(MidiColumnes.meta(0x06, "Tornada è"), 1920));
        Partitura x = Partitura.deSequencia(s, 24);
        comprova("títol en Latin-1", "A Mí Qué", x.titol);
        comprova("marcadors d'un altre programa", "{0=Intro, 96=Tornada è}", titols(x));
        // Els títols que proposa el detector
        proposa("abcdabcdxyzwabcd", "{0=A, 384=B}");
        proposa("mnopabcdabcdmnoq", "{0=A, 384=B, 768=A1}");
        proposa("abcdefgh", "-");
        Partitura ja = feta("abcdabcdxyzwabcd");
        ja.canvi(96).part = "meva";
        comprova("si ja n'hi ha, no en proposa", "{}", Detector.busca(ja).titols.toString());
    }

    static void proposa(String sona, String titols) throws Exception {
        Detector.Plec d = Detector.busca(feta(sona));
        comprova("títols de " + sona + (d == null ? "" : " " + d.marques), titols, d == null ? "-" : d.titols.toString());
    }

    /** Una partitura de compassos de 4/4, una nota rodona per lletra; les marques, columna de compàs → signes. */
    static Partitura feta(String musica, Object... marques) {
        Partitura p = new Partitura(24);
        p.titol = "t";
        ScoreChange c = p.canvi(0);
        c.nBeatsMeasure = 4; c.beatFigure = 4; c.tempo = 60; c.midiKey = 60; c.scaleMode = 'M';
        Pista t = new Pista();
        t.nom = "A";
        t.dades.put("velocity", "90");
        for (int i = 0; i < musica.length(); i++) t.notes.add(new Nota(i * 96, 96, musica.charAt(i) - 'a' + 60, 90));
        p.pistes.add(t);
        for (int i = 0; i < marques.length; i += 2)
            p.canvi((Integer) marques[i] * 96).repeats.addAll(Arrays.asList(((String) marques[i + 1]).split(",")));
        return p;
    }

    /** Una partitura amb una mica de tot. */
    static Partitura rica(int figura) {
        Partitura p = feta("abcdefgh", 0, "start", 1, "end1", 2, "back,end2,segno", 3, "endstop", 4, "tocoda", 6, "dscoda,coda");
        p.canvi(0).part = "Intro & <1>";
        p.canvi(3 * 96).part = "Tornada è";
        p.titol = "Prova & <difícil>";
        p.autor = "Algú";
        p.ajustos.add("description=Una «prova»");
        ScoreChange c0 = p.canvi(0);
        int compas = 96;
        if (figura == 8) { c0.nBeatsMeasure = 2; c0.beatFigure = 8; compas = 72; }
        if (figura == 2) { c0.nBeatsMeasure = 2; c0.beatFigure = 2; compas = 48; }
        if (compas != 96) {
            TreeMap<Integer, ScoreChange> m = new TreeMap<>(p.canvis);
            p.canvis.clear();
            for (Map.Entry<Integer, ScoreChange> e : m.entrySet()) p.canvis.put(e.getKey() / 96 * compas, e.getValue());
        }
        Pista a = p.pistes.get(0);
        a.programa = 9;
        List<Nota> ns = new ArrayList<>(a.notes);
        a.notes.clear();
        for (Nota n : ns) {
            int k = n.col / 96 * compas;
            a.notes.add(new Nota(k, compas / 2, n.pitch + 24, 90));
            a.notes.add(new Nota(k, compas / 4, n.pitch + 31, 90));
            a.notes.add(new Nota(k + compas / 2, 8, n.pitch + 25, 90));
            a.notes.add(new Nota(k + compas / 2 + 8, 16, n.pitch + 28, 40));
        }
        a.lletra(1).put(0, "Can-");
        a.lletra(1).put(compas / 2, "ta_i");
        a.lletra(1).put(compas, "balla");
        a.lletra(2).put(0, "Se-");
        a.lletra(2).put(compas / 2, "gona");
        Pista b = new Pista();
        b.id = 1; b.nom = "Baix"; b.programa = 32; b.canal = 1;
        b.dades.put("velocity", "70");
        b.dades.put("visible", "false");
        for (int i = 0; i < 8; i++) b.notes.add(new Nota(i * compas + 3, i == 5 ? compas + 9 : compas - 3, 36 + i, 70));
        b.notes.removeIf(n -> n.pitch == 42);
        p.pistes.add(b);
        Pista d = new Pista();
        d.id = Partitura.ID_BATERIA; d.nom = "DrumsTrack"; d.canal = 9;
        d.dades.put("velocity", "63");
        for (int i = 0; i < 16; i++) { d.notes.add(new Nota(i * compas / 2, 6, i % 2 == 0 ? 36 : 38, 63)); d.notes.add(new Nota(i * compas / 2, 6, 42, 63)); }
        p.pistes.add(d);
        String[] ac = {"Do[0,4,7]", "la[0,3,7,10]", "Re[0,4,7,10]/-10", "So[0,4,7,10,13]", "Do[0,1,6]", "Fa[0,5,7,10]", "ti[0,3,6,10]", "Do[0,4,7,14]",
            "Li[0,4,7,11,18]", "Mi[0,4,8,10]", "text lliure", "Do[0,2,7]", "Do[0,4,7,9]", "do[0,3,7,11]", "Do[0,7]", "do[0,3,6,9]"};
        for (int i = 0; i < 16; i++) p.acords.put(i * compas / 2, ac[i]);
        p.acords.put(compas / 4 + 1, "So[0,4,7]");
        ScoreChange x = p.canvi(3 * compas);
        x.tempo = 90; x.midiKey = 63; x.scaleMode = 'm';
        x.trackVelocities.put(1, 110);
        p.canvi(3 * compas + 12).trackInstruments.put(0, 40);
        p.canvi(4 * compas).trackInstruments.put(0, 9);
        return p;
    }

    static void rica(int figura, File sortida) throws Exception {
        Partitura p = rica(figura);
        comprova("rica/" + figura + ": MIDI", text(p, true), text(copia(p), true));
        comprova("rica/" + figura + ": MXL", text(p, true), text(mxl(p, sortida == null ? null : new File(sortida, "rica" + figura + ".mxl")), true));
        midiPlegat("rica/" + figura, p);
    }

    static String musica(Partitura p) {
        StringBuilder s = new StringBuilder();
        for (Nota n : p.pistes.get(0).notes) s.append((char) (n.pitch - 60 + 'a'));
        return s.toString();
    }

    /** Compara cada {@code X.mxl} de la carpeta amb {@code X.ms.musicxml}, que n'ha tornat el MuseScore. */
    static void museScore(File carpeta) throws Exception {
        for (File f : carpeta.listFiles()) {
            File m = new File(carpeta, f.getName().replace(".mxl", ".ms.musicxml"));
            if (!f.getName().endsWith(".mxl")) continue;
            if (!m.exists()) { comprova(f.getName() + ": MuseScore", "obert", "no s'obre"); continue; }
            comprova(f.getName() + ": MuseScore", text(new MxlLector(24, 100).llegeix(f), true), text(new MxlLector(24, 100).llegeix(m), true));
        }
        System.out.println(bones + " bé, " + dolentes + " malament");
        System.exit(dolentes > 0 ? 1 : 0);
    }

    static void ordre(String escrita, String sona, Object... marques) throws Exception {
        Partitura p = feta(escrita, marques);
        comprova("ordre " + Arrays.toString(marques), sona, musica(p.desplega()));
        comprova("MXL " + Arrays.toString(marques), text(p, true), text(mxl(p, null), true));
        midiPlegat(Arrays.toString(marques), p);
    }

    static void detecta(String sona, String escrita) throws Exception {
        Partitura p = feta(sona);
        Detector.Plec d = Detector.busca(p);
        Partitura g = d == null ? p : plega(p, d);
        comprova("detecta " + sona + " " + (d == null ? "" : d.marques), escrita, musica(g));
        comprova("detecta i desplega " + sona, sona, musica(g.desplega()));
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("-m")) museScore(new File(args[1]));
        ordre("abc", "abab" + "c", 0, "start", 2, "back");
        ordre("abc", "ababc", 2, "back");
        ordre("abc", "aabbbc", 1, "back,start", 2, "back3");
        ordre("abcd", "abacd", 0, "start", 1, "end1", 2, "back,end2", 3, "endstop");
        ordre("abcd", "abababacd".substring(0, 0) + "abab" + "acd", 0, "start", 1, "end1,end2", 2, "back,end3", 3, "endstop");
        ordre("abcd", "abcdab", 2, "fine", 4, "dcfine");
        ordre("abcde", "abcdbc", 1, "segno", 3, "fine", 4, "dsfine");
        ordre("abcde", "abcabe".substring(0, 0) + "abcdabe", 2, "tocoda", 4, "dccoda,coda");
        ordre("abcdef", "abcdbf".substring(0, 0) + "abcdebcf", 1, "segno", 3, "tocoda", 5, "dscoda,coda");
        ordre("abcd", "ababcdab", 0, "start", 2, "back,fine", 4, "dcfine");
        ordre("abcde", "abacdeac", 0, "start", 1, "end1", 2, "back,end2", 3, "endstop,fine", 5, "dcfine");
        ordre("abc", "abcabc", 3, "dc");
        ordre("abcd", "abcdabcd".substring(0, 4), 0, "start", 2, "ds");
        detecta("abcdabcd", "abcd");
        detecta("abcdabcdefgh", "abcdefgh");
        detecta("abcdabce", "abcde");
        detecta("abcdabcdabcdxy", "abcdxy");
        detecta("abcdxyzwabcd", "abcdxyzw");
        detecta("abcdabcdxyzwabcd", "abcdxyzw");
        detecta("abcdefghcdefij", "abcdefghij");
        detecta("aabbccdd", "aabbccdd");
        detecta("abcdefgh", "abcdefgh");
        parts();
        File sortida = null;
        List<File> fs = new ArrayList<>();
        for (int i = 0; i < args.length; i++) if (args[i].equals("-o")) sortida = new File(args[++i]); else fs.add(new File(args[i]));
        if (fs.isEmpty()) for (File f : new File("SongsInBooklet").listFiles()) if (f.getName().endsWith(".mid")) fs.add(f);
        for (int f : new int[]{4, 8, 2}) rica(f, sortida);
        for (File f : fs) fitxer(f, sortida);
        System.out.println(bones + " bé, " + dolentes + " malament");
        System.exit(dolentes > 0 ? 1 : 0);
    }
}
