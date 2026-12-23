package dodecagraphone.model.mxl;

import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** [CA] Petites ajudes per llegir el DOM. / [EN] Small DOM helpers. */
final class Xml {

    private Xml() {}

    static List<Element> fills(Element e, String nom) {
        List<Element> r = new ArrayList<>();
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element && (nom == null || n.getNodeName().equals(nom))) r.add((Element) n);
        return r;
    }

    /** [CA] El primer descendent pel camí de noms, o null. / [EN] First descendant along the path. */
    static Element fill(Element e, String... cami) {
        for (String nom : cami) {
            if (e == null) return null;
            Element f = null;
            for (Node n = e.getFirstChild(); n != null && f == null; n = n.getNextSibling())
                if (n instanceof Element && n.getNodeName().equals(nom)) f = (Element) n;
            e = f;
        }
        return e;
    }

    static String text(Element e, String... cami) {
        Element f = fill(e, cami);
        return f == null ? "" : f.getTextContent().trim();
    }

    static int enter(Element e, String nom, int defecte) {
        return (int) Math.round(real(text(e, nom), defecte));
    }

    static double real(String s, double defecte) {
        try { return s == null || s.trim().isEmpty() ? defecte : Double.parseDouble(s.trim()); }
        catch (NumberFormatException e) { return defecte; }
    }

    /** [CA] Classe d'alçada d'un parell step/alter. / [EN] Pitch class of a step/alter pair. */
    static int classe(Element e, String prefix) {
        String s = text(e, prefix + "-step");
        int pas = s.isEmpty() ? 0 : Math.max(0, "CDEFGAB".indexOf(s.charAt(0)));
        return Alcades.semitons(pas) + enter(e, prefix + "-alter", 0);
    }

    static String esc(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\n': sb.append("&#10;"); break;
                default: if (c >= ' ' || c == '\t') sb.append(c);
            }
        }
        return sb.toString();
    }
}
