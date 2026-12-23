package dodecagraphone.teclesControl;

import dodecagraphone.MyController;
import dodecagraphone.model.component.MyGridScore;
import dodecagraphone.model.component.MyLyrics;

import java.util.List;
import java.util.Map;

/**
 * [CA] Plegar les repeticions que ha trobat el detector: treu compassos, posa marques i
 * reparteix la lletra en estrofes. Es desfà d'un sol cop, tornant a l'estat desat.
 * <p>
 * [EN] Folding the repeats found by the detector. Undone in one step by going back to
 * the saved state.
 *
 * @author Claude IA
 * @version 5.0
 */
public class FoldEvent extends Event {

    private final MyController controller;
    private final MyGridScore.State abans, despres;
    private final Map<Integer, List<MyLyrics.LyricSegment>> lletraAbans, lletraDespres;

    /**
     * [CA] Un pas de desfer entre dos estats de la partitura. / [EN] An undo step between two states.
     */
    public FoldEvent(MyController controller, MyGridScore.State abans, Map<Integer, List<MyLyrics.LyricSegment>> lletraAbans,
                     MyGridScore.State despres, Map<Integer, List<MyLyrics.LyricSegment>> lletraDespres) {
        this.controller = controller;
        this.abans = abans;
        this.lletraAbans = lletraAbans;
        this.despres = despres;
        this.lletraDespres = lletraDespres;
    }

    @Override
    public void refer() {
        posa(despres, lletraDespres);
    }

    @Override
    public void desfer() {
        posa(abans, lletraAbans);
    }

    private void posa(MyGridScore.State estat, Map<Integer, List<MyLyrics.LyricSegment>> lletra) {
        estat.restaura();
        controller.getMyLyrics().posaTot(lletra);
        controller.refreshAfterFold();
    }
}
