package dodecagraphone.model.mxl;

/** [CA] On s'escriu cada so de la bateria General MIDI. / [EN] Staff placement of the GM drum sounds. */
final class Percussio {

    private Percussio() {}

    private static final String[] NOMS = {"Acoustic Bass Drum", "Bass Drum 1", "Side Stick", "Acoustic Snare", "Hand Clap",
        "Electric Snare", "Low Floor Tom", "Closed Hi-Hat", "High Floor Tom", "Pedal Hi-Hat", "Low Tom", "Open Hi-Hat",
        "Low-Mid Tom", "Hi-Mid Tom", "Crash Cymbal 1", "High Tom", "Ride Cymbal 1", "Chinese Cymbal", "Ride Bell", "Tambourine",
        "Splash Cymbal", "Cowbell", "Crash Cymbal 2", "Vibraslap", "Ride Cymbal 2", "Hi Bongo", "Low Bongo", "Mute Hi Conga",
        "Open Hi Conga", "Low Conga", "High Timbale", "Low Timbale", "High Agogo", "Low Agogo", "Cabasa", "Maracas",
        "Short Whistle", "Long Whistle", "Short Guiro", "Long Guiro", "Claves", "Hi Wood Block", "Low Wood Block",
        "Mute Cuica", "Open Cuica", "Mute Triangle", "Open Triangle"};
    /** Pas i octava de cada so, de 35 a 81. */
    private static final String[] LLOCS = {"E4", "F4", "C5", "C5", "E5", "C5", "F4", "G5", "G4", "D4", "A4", "G5",
        "B4", "D5", "A5", "E5", "F5", "B5", "F5", "B4", "D5", "E5", "A5", "B4", "D5", "D5", "B4", "E5", "E5", "A4", "E5", "A4",
        "F5", "D5", "C5", "B4", "G5", "G5", "B4", "B4", "E5", "E5", "A4", "D5", "D5", "A5", "A5"};

    static String nom(int midi) { return midi >= 35 && midi <= 81 ? NOMS[midi - 35] : "Percussion " + midi; }

    static String lloc(int midi) {
        String l = midi >= 35 && midi <= 81 ? LLOCS[midi - 35] : "B4";
        return "<display-step>" + l.charAt(0) + "</display-step><display-octave>" + l.charAt(1) + "</display-octave>";
    }

    /** [CA] El cap de nota (aspa per als plats). / [EN] The notehead (x for cymbals). */
    static String cap(int midi) {
        switch (midi) {
            case 37: case 42: case 44: case 46: case 49: case 51: case 52: case 53: case 55: case 57: case 59:
                return "<notehead>x</notehead>";
            default: return "";
        }
    }
}
