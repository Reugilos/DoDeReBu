/*
 * PolyForm Noncommercial License 1.0.0
 * Copyright (c) 2024-2026 Pau Bofill. Powered by Claude AI.
 * Full license / Llicència completa: LICENSE (project root / arrel del projecte)
 */
package dodecagraphone.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.List;
import javax.swing.*;

/**
 * [CA] Classe utilitària per mostrar diàlegs personalitzats a l'usuari.
 * Inclou opcions de confirmació, selecció, entrada de text i selecció
 * de fitxers MIDI, SVG i PDF.
 * <p>
 * [EN] Utility class for showing customised dialogs to the user.
 * Includes confirmation, selection, text input and file chooser dialogs
 * for MIDI, SVG and PDF files.
 *
 * @author Pau Bofill
 * @author Claude IA
 * @version 5.0
 */
public class MyDialogs {

    /**
     * [CA] Avisa que hi ha pistes amagades que no es desaran i ofereix quatre
     * respostes: Cancel·la (no es desa res), Continua (només les visibles),
     * Desa-les totes i Tria (un segon diàleg amb una casella per pista).
     * Cancel·lar el diàleg de selecció torna a la pregunta principal.
     * <p>
     * [EN] Warns that hidden tracks will not be saved and offers four answers:
     * Cancel (save nothing), Continue (visible ones only), Save all and Choose
     * (a second dialog with a checkbox per track). Cancelling the selection
     * dialog goes back to the main question.
     *
     * @param amagades [CA] pistes amagades amb contingut (pot incloure la d'acords) /
     *                 [EN] hidden tracks with content (may include the chord track)
     * @param chordTrackId [CA] id de la pista d'acords, per posar-li nom traduït /
     *                     [EN] chord track id, to give it a translated name
     * @param drumsTrackId [CA] id de la pista de bateria, idem /
     *                     [EN] drums track id, same
     * @return [CA] ids de les amagades a desar (buit = cap), o {@code null} si es cancel·la /
     *         [EN] ids of the hidden tracks to save (empty = none), or {@code null} on cancel
     */
    public static java.util.Set<Integer> demanaPistesAmagades(
            List<dodecagraphone.model.mixer.MyTrack> amagades, int chordTrackId, int drumsTrackId) {
        Object[] opcions = {
            I18n.t("save.hidden.cancel"),
            I18n.t("save.hidden.continue"),
            I18n.t("save.hidden.all"),
            I18n.t("save.hidden.choose")
        };
        StringBuilder llista = new StringBuilder();
        for (dodecagraphone.model.mixer.MyTrack t : amagades) {
            llista.append("\n  • ").append(nomPista(t, chordTrackId, drumsTrackId));
        }
        while (true) {
            int r = JOptionPane.showOptionDialog(
                    null, I18n.t("save.hidden.message") + "\n\n"
                            + I18n.t("save.hidden.list") + llista,
                    I18n.t("save.hidden.title"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                    null, opcions, opcions[1]);
            java.util.Set<Integer> ids = new java.util.LinkedHashSet<>();
            if (r == 1) return ids;
            if (r == 2) {
                for (dodecagraphone.model.mixer.MyTrack t : amagades) ids.add(t.getId());
                return ids;
            }
            if (r != 3) return null;   // Cancel·la o diàleg tancat
            JPanel panel = new JPanel();
            panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
            panel.add(new JLabel(I18n.t("save.hidden.choose.message")));
            java.util.List<JCheckBox> caselles = new java.util.ArrayList<>();
            for (dodecagraphone.model.mixer.MyTrack t : amagades) {
                JCheckBox cb = new JCheckBox(nomPista(t, chordTrackId, drumsTrackId), true);
                caselles.add(cb);
                panel.add(cb);
            }
            int ok = JOptionPane.showConfirmDialog(null, panel,
                    I18n.t("save.hidden.title"),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (ok != JOptionPane.OK_OPTION) continue;   // torna a la pregunta
            for (int i = 0; i < caselles.size(); i++) {
                if (caselles.get(i).isSelected()) ids.add(amagades.get(i).getId());
            }
            return ids;
        }
    }

    private static String nomPista(dodecagraphone.model.mixer.MyTrack t, int chordTrackId, int drumsTrackId) {
        if (t.getId() == chordTrackId) return I18n.t("mixer.chordTrack");
        if (t.getId() == drumsTrackId) return I18n.t("mixer.drumsTrack");
        String n = t.getName();
        return (n == null || n.isBlank()) ? "Track " + (t.getId() + 1) : n;
    }

    /**
     * [CA] Pregunta si cal transportar la partitura, amb tres respostes: no,
     * amunt o avall. Amunt i avall porten a la mateixa tonalitat i es
     * diferencien només en el registre (una octava).
     * <p>
     * [EN] Asks whether the score should be transposed, with three answers: no,
     * up or down. Up and down reach the same key and differ only in register
     * (one octave).
     *
     * @param missatge [CA] pregunta / [EN] question
     * @param titol    [CA] títol del diàleg / [EN] dialog title
     * @return [CA] 0 = no, 1 = amunt, 2 = avall (0 també si es tanca el diàleg) /
     *         [EN] 0 = no, 1 = up, 2 = down (0 also if the dialog is closed)
     */
    public static int demanaTransposicio(String missatge, String titol) {
        Object[] opcions = {
            I18n.t("keyButton.transpose.up"),
            I18n.t("keyButton.transpose.down"),
            I18n.t("keyButton.transpose.no")
        };
        int r = JOptionPane.showOptionDialog(
                null, missatge, titol,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null, opcions, opcions[0]);
        if (r == 0) return 1;   // amunt
        if (r == 1) return 2;   // avall
        return 0;               // no, o diàleg tancat
    }

    /**
     * [CA] Pregunta si el PDF s'ha d'obrir (en un fitxer temporal) o desar.
     * <p>
     * [EN] Asks whether the PDF should be opened (from a temporary file) or saved.
     *
     * @return [CA] 0 = Obre, 1 = Salva, -1 = diàleg tancat (cancel·la) /
     *         [EN] 0 = Open, 1 = Save, -1 = dialog closed (cancel)
     */
    public static int demanaObreOSalva(String missatge, String titol) {
        Object[] opcions = {
            I18n.t("print.output.open"),
            I18n.t("print.output.save")
        };
        // 0 = Obre, 1 = Salva, -1 = tancat la finestra (cancel·la)
        return JOptionPane.showOptionDialog(
                null, missatge, titol,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null, opcions, opcions[0]);
    }

    /**
     * [CA] Pregunta l'orientació del dodecagrama en blanc: vertical (files
     * apilades, amb l'opció de conservar les marques inicials) o apaisat
     * (una sola pàgina sencera, sempre sense marques ni barres de compàs).
     * <p>
     * [EN] Asks the orientation of the blank dodecagram: portrait (stacked
     * rows, with the option to keep the initial marks) or landscape (one
     * full page, always with no marks and no measure bars).
     *
     * @param missatge [CA] pregunta / [EN] question
     * @param titol    [CA] títol del diàleg / [EN] dialog title
     * @return [CA] cert per apaisat, fals per vertical (també si es tanca el diàleg) /
     *         [EN] true for landscape, false for portrait (also if the dialog is closed)
     */
    public static boolean demanaOrientacioBuit(String missatge, String titol) {
        Object[] opcions = {
            I18n.t("print.blank.orientation.vertical"),
            I18n.t("print.blank.orientation.landscape")
        };
        int r = JOptionPane.showOptionDialog(
                null, missatge, titol,
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null, opcions, opcions[0]);
        return r == 1;   // apaisat
    }

    /**
     * [CA] Mostra un diàleg de confirmació amb opcions Sí i No.
     * <p>
     * [EN] Shows a confirmation dialog with Yes and No options.
     *
     * @param missatge [CA] Missatge a mostrar / [EN] Message to display
     * @param titol    [CA] Títol de la finestra / [EN] Window title
     * @return [CA] JOptionPane.YES_OPTION o NO_OPTION / [EN] JOptionPane.YES_OPTION or NO_OPTION
     */
    public static int demanaConfirmacio(String missatge, String titol) {
        return JOptionPane.showConfirmDialog(
                null,
                missatge,
                titol,
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
        );
    }

    /**
     * [CA] Mostra un diàleg amb una llista d'opcions perquè l'usuari en seleccioni una.
     * <p>
     * [EN] Shows a dialog with a list of options for the user to select one.
     *
     * @param prompt          [CA] Missatge principal del diàleg / [EN] Dialog main message
     * @param header          [CA] Títol del diàleg / [EN] Dialog title
     * @param opcions         [CA] Array d'opcions a mostrar / [EN] Array of options to display
     * @param opcioPerDefecte [CA] Índex de l'opció seleccionada inicialment / [EN] Index of initially selected option
     * @return [CA] L'opció seleccionada, o null si es cancel·la / [EN] Selected option, or null if cancelled
     */
    public static String seleccionaOpcio(String prompt, String header, String[] opcions, int opcioPerDefecte) {
        return (String) JOptionPane.showInputDialog(
                null,
                prompt,
                header,
                JOptionPane.PLAIN_MESSAGE,
                null,
                opcions,
                opcions[opcioPerDefecte]
        );
    }

    /**
     * [CA] Diàleg amb un <b>desplegable</b> d'opcions i, a sota, una <b>finestreta de text</b>
     * per escriure la mateixa cosa lliurement (p. ex. un acord). Retorna {@code null} si es
     * cancel·la; si no, un array {@code {opcioTriada, textEscrit}} (el text, retallat, pot ser
     * buit: llavors mana el desplegable).
     * <p>
     * [EN] Dialog with a drop-down of options and, below, a free text field. Returns
     * {@code null} on cancel, otherwise {@code {selectedOption, typedText}} (the trimmed
     * text may be empty, in which case the drop-down rules).
     *
     * @param prompt     [CA] missatge sobre el desplegable / [EN] message above the drop-down
     * @param header     [CA] títol / [EN] title
     * @param opcions    [CA] opcions del desplegable / [EN] drop-down options
     * @param defecte    [CA] índex de l'opció per defecte / [EN] default option index
     * @param textPrompt [CA] missatge sobre la finestreta de text / [EN] message above the text field
     * @return [CA] {@code {String opcio, String text}} o {@code null} / [EN] {@code {option, text}} or {@code null}
     */
    public static Object[] seleccionaOpcioIText(String prompt, String header, String[] opcions,
                                                int defecte, String textPrompt) {
        javax.swing.JComboBox<String> combo = new javax.swing.JComboBox<>(opcions);
        combo.setSelectedIndex(defecte);
        javax.swing.JTextField camp = new javax.swing.JTextField(20);
        javax.swing.JPanel panell = new javax.swing.JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        panell.add(new javax.swing.JLabel(prompt));
        panell.add(combo);
        panell.add(new javax.swing.JLabel(textPrompt));
        panell.add(camp);
        int r = JOptionPane.showConfirmDialog(null, panell, header,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return null;
        return new Object[] { combo.getSelectedItem(), camp.getText().trim() };
    }

    /**
     * [CA] Una llista on es pot triar un text o escriure'n un altre, amb D'acord i Cancel·la.
     * [EN] A list to choose a text from, or to type another one, with OK and Cancel.
     *
     * @param opcions [CA] els que s'ofereixen / [EN] the offered ones
     * @param defecte [CA] el que surt escrit / [EN] the initial text
     * @return [CA] el text, o null si es cancel·la / [EN] the text, or null if cancelled
     */
    public static String demanaTriaOText(java.awt.Component pare, String prompt, String header, String[] opcions, String defecte) {
        javax.swing.JComboBox<String> combo = new javax.swing.JComboBox<>(opcions);
        combo.setEditable(true);
        combo.setMaximumRowCount(opcions.length);
        combo.setSelectedItem(defecte);
        javax.swing.JPanel panell = new javax.swing.JPanel(new java.awt.GridLayout(0, 1, 0, 4));
        panell.add(new javax.swing.JLabel(prompt));
        panell.add(combo);
        int r = JOptionPane.showConfirmDialog(pare, panell, header, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        // Del camp i no de getSelectedItem: el que s'acaba d'escriure encara no hi és.
        return r == JOptionPane.OK_OPTION ? combo.getEditor().getItem().toString().trim() : null;
    }

    /**
     * [CA] Mostra un diàleg perquè l'usuari introdueixi text.
     * Retorna null si l'usuari cancel·la o no introdueix res.
     * <p>
     * [EN] Shows a dialog for the user to enter text.
     * Returns null if the user cancels or enters nothing.
     *
     * @param prompt [CA] Missatge principal / [EN] Main message
     * @param header [CA] Títol del diàleg / [EN] Dialog title
     * @return [CA] El text introduït (trimmat), o null / [EN] The entered text (trimmed), or null
     */
    public static String mostraInputDialog(String prompt, String header) {
        String resposta = JOptionPane.showInputDialog(
                null,
                prompt,
                header,
                JOptionPane.PLAIN_MESSAGE
        );
        if (resposta == null || resposta.trim().isEmpty()) {
            return null;
        }
        return resposta.trim();
    }

    /**
     * [CA] Mostra un diàleg amb un valor predefinit perquè l'usuari introdueixi text.
     * Retorna null si es cancel·la o el camp és buit.
     * <p>
     * [EN] Shows a dialog with a predefined value for the user to edit.
     * Returns null if cancelled or if the field is empty.
     *
     * @param prompt       [CA] Missatge principal / [EN] Main message
     * @param header       [CA] Títol del diàleg / [EN] Dialog title
     * @param defaultValue [CA] Valor que apareix com a suggeriment / [EN] Value shown as suggestion
     * @return [CA] El text introduït, o null / [EN] The entered text, or null
     */
    public static String mostraInputDialog(String prompt, String header, String defaultValue) {
        Object ob = JOptionPane.showInputDialog(
                null,
                prompt,
                header,
                JOptionPane.PLAIN_MESSAGE,
                null,
                null,
                defaultValue
        );
        if (ob == null) {
            return null;
        }
        String resposta = (String) ob;
        if (resposta == null || resposta.trim().isEmpty()) {
            return null;
        }
        return resposta.trim();
    }

    /**
     * [CA] Com {@link #mostraInputDialog(String, String, String)} però distingeix
     * entre camp buit (retorna {@code ""}) i cancel·lació (retorna {@code null}).
     * <p>
     * [EN] Like {@link #mostraInputDialog(String, String, String)} but distinguishes
     * between an empty field (returns {@code ""}) and cancellation (returns {@code null}).
     *
     * @param prompt       [CA] Missatge principal / [EN] Main message
     * @param header       [CA] Títol del diàleg / [EN] Dialog title
     * @param defaultValue [CA] Valor per defecte / [EN] Default value
     * @return [CA] Text introduït (pot ser buit), o null si es cancel·la /
     *         [EN] Entered text (may be empty), or null if cancelled
     */
    public static String mostraInputDialogAllowEmpty(String prompt, String header, String defaultValue) {
        Object ob = JOptionPane.showInputDialog(
                null, prompt, header,
                JOptionPane.PLAIN_MESSAGE, null, null, defaultValue);
        if (ob == null) return null;          // cancel·lat
        return ((String) ob).trim();          // "" si buit, text si hi ha contingut
    }

    /**
     * [CA] Mostra un missatge d'error en un diàleg.
     * <p>
     * [EN] Shows an error message in a dialog.
     *
     * @param missatge [CA] Missatge d'error / [EN] Error message
     * @param titol    [CA] Títol del diàleg / [EN] Dialog title
     */
    public static void mostraError(String missatge, String titol) {
        JOptionPane.showMessageDialog(null, missatge, titol, JOptionPane.ERROR_MESSAGE);
    }

    /**
     * [CA] Mostra un missatge informatiu en un diàleg.
     * <p>
     * [EN] Shows an informational message in a dialog.
     *
     * @param missatge [CA] Missatge a mostrar / [EN] Message to display
     * @param titol    [CA] Títol del diàleg / [EN] Dialog title
     */
    /**
     * [CA] Demana l'idioma de la interfície. La pregunta surt en <b>tots</b> els
     * idiomes instal·lats alhora, perquè a la primera arrencada no se sap quin
     * entén qui mira la pantalla, i hi ha un botó per idioma retolat amb el nom
     * que aquell idioma es dóna a si mateix.
     * <p>
     * Els idiomes es descobreixen sols: deixar un {@code messages_XX.properties}
     * a {@code resources/i18n/} ja hi afegeix el botó, sense tocar codi. Si
     * aquell fitxer encara no porta {@code main.selectLanguage}, la seva línia
     * no surt a la pregunta, però el botó hi és igualment; i si no porta
     * {@code language.name}, el botó es reretola amb el nom que en dóna Java.
     * <p>
     * Es crida <b>abans</b> de construir la finestra principal, perquè tota la
     * interfície es munti ja en l'idioma triat.
     * <p>
     * [EN] Asks for the interface language. The question appears in <b>every</b>
     * installed language at once, because on first run there is no way to know
     * which one the person reads, and there is one button per language labelled
     * with the name that language gives itself.
     * <p>
     * Languages are discovered automatically: dropping a
     * {@code messages_XX.properties} into {@code resources/i18n/} adds its
     * button with no code change. If that file does not carry
     * {@code main.selectLanguage} yet, its line is left out of the question but
     * the button is still there; and without {@code language.name} the button
     * falls back to Java's own name for the language.
     *
     * @param parent [CA] Component pare (pot ser null) / [EN] Parent component (may be null)
     * @return [CA] Tag de l'idioma triat, o {@code null} si es tanca sense triar /
     *         [EN] Chosen language tag, or {@code null} if closed without choosing
     */
    public static String triaIdioma(Component parent) {
        List<String> tags = I18n.getInstalledLanguageTags();

        // La pregunta, en cada idioma que l'hagi traduïda. Un idioma acabat
        // d'afegir que encara no porti la clau no hi posa línia, per no ensenyar
        // un ??main.selectLanguage??, però sí que té el seu botó.
        StringBuilder sb = new StringBuilder();
        for (String tag : tags) {
            if (!I18n.hasKey(tag, "main.selectLanguage")) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(System.lineSeparator());
            }
            sb.append(I18n.tIn(java.util.Locale.forLanguageTag(tag), "main.selectLanguage"));
        }
        if (sb.length() == 0) {
            sb.append("Select input language"); // cap bundle amb la clau: millor això que res
        }

        String[] botons = new String[tags.size()];
        for (int i = 0; i < tags.size(); i++) {
            botons[i] = I18n.getLanguageDisplayName(tags.get(i));
        }

        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setOpaque(false);
        area.setFocusable(false);
        area.setFont(UIManager.getFont("Label.font") != null
                ? UIManager.getFont("Label.font")
                : new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        int tria = JOptionPane.showOptionDialog(parent, area, I18n.tIn(java.util.Locale.ENGLISH, "main.selectLanguage"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, botons, botons[0]);

        return (tria >= 0 && tria < tags.size()) ? tags.get(tria) : null;
    }

    /**
     * [CA] Mostra el missatge que explica on és el {@code config.properties},
     * en l'idioma actiu — que a l'arrencada és el que s'acaba de triar a
     * {@link #triaIdioma(Component)}. Substitueix el
     * {@code System.out.println} que hi havia: a la versió portable ningú no
     * veu la consola.
     * <p>
     * [EN] Shows the message explaining where {@code config.properties} lives,
     * in the active language — at startup, the one just picked in
     * {@link #triaIdioma(Component)}. This replaces the former
     * {@code System.out.println}: nobody sees the console in the portable build.
     *
     * @param parent     [CA] Component pare per centrar-hi el diàleg (pot ser null) /
     *                   [EN] Parent component to centre on (may be null)
     * @param appName    [CA] Nom i versió de l'aplicació / [EN] Application name and version
     * @param configPath [CA] Ruta del config.properties / [EN] Path to config.properties
     */
    public static void mostraBenvinguda(Component parent, String appName, String configPath) {
        JTextArea area = new JTextArea(I18n.f("main.welcome", appName, configPath));
        area.setEditable(false);
        area.setOpaque(false);
        area.setFocusable(false);
        area.setFont(UIManager.getFont("Label.font") != null
                ? UIManager.getFont("Label.font")
                : new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(null);
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        // Prou alt per als tres idiomes; amb més, el scroll s'encarrega de la resta.
        Dimension pref = area.getPreferredSize();
        scroll.setPreferredSize(new Dimension(
                Math.min(pref.width + 30, 900),
                Math.min(pref.height + 10, 600)));

        JOptionPane.showMessageDialog(parent, scroll, appName, JOptionPane.INFORMATION_MESSAGE);
    }

    public static void mostraMissatge(String missatge, String titol) {
        JOptionPane.showMessageDialog(null, missatge, titol, JOptionPane.PLAIN_MESSAGE);
    }

    /**
     * [CA] Mostra un diàleg personalitzat amb un camp de text i una llista
     * desplegable. L'usuari pot introduir text o triar una opció. Si s'introdueix
     * text, té prioritat sobre la selecció del desplegable.
     * <p>
     * [EN] Shows a custom dialog with a text field and a combo box. The user
     * can enter text or choose an option. If text is entered, it takes priority
     * over the combo selection.
     * A number is returned as typed; a name (even partial, e.g. «sax», «guit»)
     * is searched in the list and the user is asked to confirm it.
     *
     * @param parent   [CA] Component pare per centrar el diàleg / [EN] Parent component for centering
     * @param prompt   [CA] Missatge inicial del diàleg / [EN] Initial dialog message
     * @param header   [CA] Títol del diàleg / [EN] Dialog title
     * @param dataList [CA] Llista d'opcions per al desplegable / [EN] List of options for the combo box
     * @return [CA] El text introduït o seleccionat, o null si es cancel·la /
     *         [EN] The entered or selected text, or null if cancelled
     */
    public static String showDialog(Component parent, String prompt, String header, List<String> dataList) {
        JDialog dialog = new JDialog((Frame) null, header, true);
        dialog.setLayout(new BorderLayout());

        JTextField textField = new JTextField(20);
        JPanel inputPanel = new JPanel();
        inputPanel.add(new JLabel(prompt));
        inputPanel.add(textField);
        dialog.add(inputPanel, BorderLayout.NORTH);

        JComboBox<String> comboBox = new JComboBox<>(dataList.toArray(new String[0]));
        comboBox.setSelectedIndex(-1);
        JPanel comboPanel = new JPanel();
        comboPanel.add(new JLabel(I18n.t("dialogs.selectFromList")));
        comboPanel.add(comboBox);
        dialog.add(comboPanel, BorderLayout.CENTER);

        JButton okButton = new JButton(I18n.t("btn.ok"));
        JButton cancelButton = new JButton(I18n.t("btn.cancel"));

        JPanel buttonPanel = new JPanel();
        buttonPanel.add(okButton);
        buttonPanel.add(cancelButton);
        dialog.add(buttonPanel, BorderLayout.SOUTH);

        final String[] userInput = {null};

        ActionListener acceptAction = (ActionEvent e) -> {
            String textValue = textField.getText().trim();
            String comboValue = (String) comboBox.getSelectedItem();

            if (textValue.isEmpty()) {
                // Res escrit: mana el desplegable
                userInput[0] = comboValue;
            } else if (comencaPerNumero(textValue)) {
                // Un número (o «65 altsax»): tal qual, com sempre
                userInput[0] = textValue;
            } else {
                // Un nom, encara que sigui parcial: es busca a la llista i es demana
                // confirmació. Si no se'n tria cap, el diàleg es queda obert perquè
                // es pugui corregir el text.
                String triat = triaPerNom(dialog, textValue, dataList);
                if (triat == null) return;
                userInput[0] = triat;
            }

            dialog.dispose();
        };

        okButton.addActionListener(acceptAction);
        textField.addActionListener(acceptAction);
        comboBox.addActionListener(acceptAction);

        cancelButton.addActionListener(e -> {
            userInput[0] = null;
            dialog.dispose();
        });

        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);

        return userInput[0];
    }

    /** [CA] Cert si la primera paraula del text és un número. / [EN] True if the first word is a number. */
    private static boolean comencaPerNumero(String text) {
        String primera = text.trim().split(" ")[0];
        if (primera.isEmpty()) return false;
        for (int i = 0; i < primera.length(); i++) {
            if (!Character.isDigit(primera.charAt(i))) return false;
        }
        return true;
    }

    /** [CA] Minúscules i sense accents, per cercar sense mirar-los. / [EN] Lower-case, accent-free. */
    private static String normalitzaPerCercar(String text) {
        String n = java.text.Normalizer.normalize(text == null ? "" : text, java.text.Normalizer.Form.NFD);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n.length(); i++) {
            char c = n.charAt(i);
            if (Character.getType(c) != Character.NON_SPACING_MARK) sb.append(c);
        }
        return sb.toString().toLowerCase();
    }

    /**
     * [CA] Cerca per nom a una llista: cada paraula escrita ha de ser en alguna
     * part de l'element (sense mirar majúscules ni accents), i l'ordre no
     * importa. Sense cap resultat, ho diu; amb un de sol, en demana confirmació;
     * amb diversos, deixa triar-ne un.
     * <p>
     * [EN] Searches the list by name (every typed word must appear somewhere in
     * the item, ignoring case and accents). No match: says so; one: asks for
     * confirmation; several: lets the user pick.
     *
     * @return [CA] l'element triat, o {@code null} si no n'hi ha o l'usuari no el confirma /
     *         [EN] the chosen item, or null if none or not confirmed
     */
    private static String triaPerNom(Component parent, String consulta, List<String> dades) {
        String[] paraules = normalitzaPerCercar(consulta).trim().split(" +");
        java.util.List<String> trobats = new java.util.ArrayList<>();
        for (String d : dades) {
            String dn = normalitzaPerCercar(d);
            boolean totes = true;
            for (String w : paraules) {
                if (!dn.contains(w)) { totes = false; break; }
            }
            if (totes) trobats.add(d);
        }
        String titol = I18n.t("dialogs.search.title");
        if (trobats.isEmpty()) {
            JOptionPane.showMessageDialog(parent, I18n.f("dialogs.search.none", consulta), titol,
                    JOptionPane.WARNING_MESSAGE);
            return null;
        }
        if (trobats.size() == 1) {
            int r = JOptionPane.showConfirmDialog(parent, I18n.f("dialogs.search.one", trobats.get(0).trim()),
                    titol, JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            return r == JOptionPane.YES_OPTION ? trobats.get(0) : null;
        }
        Object r = JOptionPane.showInputDialog(parent, I18n.f("dialogs.search.many", trobats.size(), consulta),
                titol, JOptionPane.QUESTION_MESSAGE, null, trobats.toArray(), trobats.get(0));
        return r == null ? null : (String) r;
    }

    /** [CA] Clau de config per al darrer directori MIDI / [EN] Config key for the last MIDI directory */
    public static final String CONFIG_KEY_LAST_DIR = "lastDirectory";
    /** [CA] Clau de config per al darrer directori SVG / [EN] Config key for the last SVG directory */
    public static final String CONFIG_KEY_LAST_DIR_SVG = "lastDirectorySvg";
    /** [CA] Clau de config per al darrer directori PDF / [EN] Config key for the last PDF directory */
    public static final String CONFIG_KEY_LAST_DIR_PDF = "lastDirectoryPdf";

    /** [CA] Darrer directori usat per a MIDI / [EN] Last directory used for MIDI */
    public static File lastDirectory = null;
    /** [CA] Darrer directori usat per a SVG / [EN] Last directory used for SVG */
    public static File lastDirectorySvg = null;
    /** [CA] Darrer directori usat per a PDF / [EN] Last directory used for PDF */
    public static File lastDirectoryPdf = null;

    /**
     * [CA] Inicialitza els darrers directoris a partir de la configuració guardada.
     * <p>
     * [EN] Initialises the last directories from the saved configuration.
     */
    public static void initDialogs() {
        // Només es llegeixen del config la primera vegada: en refer la interfície (mode
        // piano temporal) es tornaria a cridar i trepitjaria les carpetes d'aquesta sessió.
        if (lastDirectory == null)    lastDirectory    = getLastDirectoryFromConfig();
        if (lastDirectorySvg == null) lastDirectorySvg = getLastDirectorySvgFromConfig();
        if (lastDirectoryPdf == null) lastDirectoryPdf = getLastDirectoryPdfFromConfig();
    }

    private static File getLastDirectoryFromConfig() {
        String path = AppConfig.get().get(CONFIG_KEY_LAST_DIR, null);
        if (path != null) {
            File dir = new File(path);
            if (dir.exists() && dir.isDirectory()) {
                return dir;
            }
        }
        return new File(System.getProperty("user.dir"));
    }

    private static File getLastDirectorySvgFromConfig() {
        String path = AppConfig.get().get(CONFIG_KEY_LAST_DIR_SVG, null);
        if (path != null) {
            File dir = new File(path);
            if (dir.exists() && dir.isDirectory()) {
                return dir;
            }
        }
        return new File(System.getProperty("user.dir"));
    }

    private static File getLastDirectoryPdfFromConfig() {
        String path = AppConfig.get().get(CONFIG_KEY_LAST_DIR_PDF, null);
        if (path != null) {
            File dir = new File(path);
            if (dir.exists() && dir.isDirectory()) {
                return dir;
            }
        }
        return new File(System.getProperty("user.dir"));
    }

    /**
     * [CA] Mostra un diàleg per seleccionar un fitxer MIDI per llegir.
     * <p>
     * [EN] Shows a dialog to select a MIDI file for reading.
     *
     * @param parent      [CA] Component pare per centrar el diàleg / [EN] Parent component for centering
     * @param defaultFile [CA] Ruta suggerida inicialment / [EN] Initially suggested path
     * @return [CA] El camí absolut del fitxer seleccionat, o null si es cancel·la /
     *         [EN] The absolute path of the selected file, or null if cancelled
     */
    public static String seleccionaFitxerLectura(Component parent, String defaultFile) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        // El L&F torna les fonts al seu valor: es tornen a ampliar (idempotent).
        DrawKit.ampliaFontsDeSwing();

        File cwd = new File(System.getProperty("user.dir"));
        File startDir = (lastDirectory != null && lastDirectory.exists()) ? lastDirectory : cwd;

        JFileChooser chooser = new JFileChooser(startDir);
        chooser.setDialogTitle(I18n.t("dialogs.selectFile"));
        chooser.setDialogType(JFileChooser.OPEN_DIALOG);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        javax.swing.filechooser.FileFilter totes = new javax.swing.filechooser.FileNameExtensionFilter(
                I18n.t("dialogs.fileFilter.scores"), "mid", "midi", "mxl", "musicxml", "xml");
        chooser.addChoosableFileFilter(totes);
        chooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(I18n.t("dialogs.fileFilter.midi"), "mid", "midi"));
        chooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(I18n.t("dialogs.fileFilter.mxl"), "mxl", "musicxml", "xml"));
        chooser.setFileFilter(totes);

        if (defaultFile != null && !defaultFile.trim().isEmpty()) {
            String df = defaultFile.trim();
            File suggested = new File(df);
            if (!suggested.isAbsolute()) {
                suggested = new File(startDir, df);
            }
            chooser.setSelectedFile(suggested);
        }

        int result = chooser.showOpenDialog(parent);
        if (result != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        File selected = chooser.getSelectedFile();
        if (selected == null) {
            return null;
        }

        File parentDir = selected.getParentFile();
        if (parentDir != null && parentDir.exists()) {
            lastDirectory = parentDir;
        }

        return selected.getAbsolutePath();
    }

    /**
     * [CA] El fitxer amb què es desa: si el nom escrit ja diu {@code .mid} o {@code .mxl}, mana el
     * nom; si no, el tipus triat a la llista.
     * [EN] The file to save to: an explicit {@code .mid} or {@code .mxl} wins, otherwise the chosen type.
     */
    static File scoreFile(File f, boolean mxl) {
        String nom = f.getName().toLowerCase(java.util.Locale.ROOT);
        if (nom.endsWith(".mid") || nom.endsWith(".mxl")) return f;
        return withScoreExtension(f, mxl);
    }

    /** [CA] El mateix nom amb {@code .ddcgr.mid} o {@code .ddcgr.mxl}. / [EN] Same name, given extension. */
    static File withScoreExtension(File f, boolean mxl) {
        String base = f.getName().replaceFirst("(?i)\\.(midi?|mxl|musicxml|xml)$", "").replaceFirst("(?i)\\.ddcgr$", "");
        return new File(f.getParentFile(), base + (mxl ? ".ddcgr.mxl" : ".ddcgr.mid"));
    }

    /**
     * [CA] Mostra un diàleg per desar un fitxer (MIDI, SVG o PDF), amb
     * validació d'extensió i confirmació de sobreescriptura.
     * <p>
     * [EN] Shows a dialog for saving a file (MIDI, SVG or PDF), with extension
     * validation and overwrite confirmation.
     *
     * @param parent      [CA] Component pare per centrar el diàleg / [EN] Parent component for centering
     * @param defaultFile [CA] Nom de fitxer suggerit / [EN] Suggested file name
     * @param fileType    [CA] Tipus de fitxer: "svg", "pdf" o qualsevol altre per a MIDI /
     *                    [EN] File type: "svg", "pdf" or anything else for MIDI
     * @return [CA] El camí absolut del fitxer seleccionat per escriure, o null si es cancel·la /
     *         [EN] The absolute path of the file selected for writing, or null if cancelled
     */
    public static String seleccionaFitxerEscriptura(Component parent, String defaultFile, String fileType) {
        boolean isSvg = "svg".equalsIgnoreCase(fileType);
        boolean isPdf = "pdf".equalsIgnoreCase(fileType);

        File lastDir = lastDirectory;
        if (isSvg) lastDir = lastDirectorySvg;
        else if (isPdf) lastDir = lastDirectoryPdf;

        File cwd = new File(System.getProperty("user.dir"));
        File startDir = (lastDir != null && lastDir.exists()) ? lastDir : cwd;

        final String fullExt   = isSvg ? "svg" : "ddcgr.pdf";
        final javax.swing.filechooser.FileFilter filtreMid = new javax.swing.filechooser.FileNameExtensionFilter(
                I18n.t("dialogs.fileFilter.ddcgrMid"), "mid", "midi");
        final javax.swing.filechooser.FileFilter filtreMxl = new javax.swing.filechooser.FileNameExtensionFilter(
                I18n.t("dialogs.fileFilter.ddcgrMxl"), "mxl");
        JFileChooser chooser = new JFileChooser(startDir) {
            @Override
            public void approveSelection() {
                File f = getSelectedFile();
                if (f == null) { super.approveSelection(); return; }
                File fixed = isSvg || isPdf ? ensureExtensionOnce(f, fullExt)
                        : scoreFile(f, getFileFilter() == filtreMxl);
                if (!fixed.equals(f)) setSelectedFile(fixed);
                super.approveSelection();
            }
        };

        chooser.setDialogTitle(I18n.t("dialogs.saveFile"));
        chooser.setDialogType(JFileChooser.SAVE_DIALOG);

        if (isSvg) {
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(I18n.t("dialogs.fileFilter.svg"), "svg"));
        } else if (isPdf) {
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(I18n.t("print.pdfFilter"), "pdf"));
        } else {
            // El tipus es tria a la llista de baix, i el nom el segueix.
            chooser.setAcceptAllFileFilterUsed(false);
            chooser.addChoosableFileFilter(filtreMid);
            chooser.addChoosableFileFilter(filtreMxl);
            chooser.setFileFilter(defaultFile != null && defaultFile.endsWith(".mxl") ? filtreMxl : filtreMid);
            chooser.addPropertyChangeListener(JFileChooser.FILE_FILTER_CHANGED_PROPERTY, e -> {
                String nom = chooser.getUI() instanceof javax.swing.plaf.basic.BasicFileChooserUI
                        ? ((javax.swing.plaf.basic.BasicFileChooserUI) chooser.getUI()).getFileName() : null;
                if (nom == null || nom.isBlank()) nom = defaultFile;
                if (nom == null || nom.isBlank()) return;
                File f = new File(nom);
                if (!f.isAbsolute()) f = new File(chooser.getCurrentDirectory(), nom);
                chooser.setSelectedFile(withScoreExtension(f, chooser.getFileFilter() == filtreMxl));
            });
        }

        if (defaultFile != null && !defaultFile.trim().isEmpty()) {
            String df = defaultFile.trim();
            File suggested = new File(df);
            if (!suggested.isAbsolute()) suggested = new File(startDir, df);
            chooser.setSelectedFile(suggested);
        }

        int result = chooser.showSaveDialog(parent);
        if (result != JFileChooser.APPROVE_OPTION) return null;

        File selected = chooser.getSelectedFile();
        if (selected == null) return null;

        File parentDir = selected.getParentFile();
        if (isSvg) lastDirectorySvg = parentDir;
        else if (isPdf) lastDirectoryPdf = parentDir;
        else lastDirectory = parentDir;

        return selected.getAbsolutePath();
    }

    private static File ensureExtensionOnce(File f, String ext) {
        String path = f.getAbsolutePath();
        String lower = path.toLowerCase();
        String dotExt = "." + ext.toLowerCase();
        if (lower.endsWith(dotExt)) return f;
        // Si l'extensió és composta (ex. "ddcgr.pdf", "ddcgr.mid") i l'usuari ha posat
        // la part final (ex. ".pdf", ".mid", ".midi"), substituïm en lloc d'afegir.
        int dotIdx = ext.lastIndexOf('.');
        if (dotIdx > 0) {
            String simpleSuffix = "." + ext.substring(dotIdx + 1).toLowerCase();
            if (simpleSuffix.equals(".mid")) {
                // MIDI: .mid i .ddcgr.mid son ambdós vàlids; no forcem .ddcgr.mid
                if (lower.endsWith(".mid")) return f;
                if (lower.endsWith(".midi")) return new File(path.substring(0, path.length() - 5) + ".mid");
            } else if (lower.endsWith(simpleSuffix)) {
                return new File(path.substring(0, path.length() - simpleSuffix.length()) + dotExt);
            }
        } else if ("mid".equals(ext) && lower.endsWith(".midi")) {
            return f;
        }
        return new File(path + dotExt);
    }
}
