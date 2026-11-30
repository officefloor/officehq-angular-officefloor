package net.officefloor.hq.app.period;

import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Takes the checked rollover back, records ROLLOVER_UNDONE and responds with how many periods were removed. */
public class UndoRollover {
    public void undo(@Val ValidRolloverUndo request, RolloverRepository rollovers, Audit audit,
            ObjectResponse<Map<String, Integer>> response) {
        RolloverRecord rollover = request.rollover();
        rollovers.undo(rollover);
        audit.record("ROLLOVER_UNDONE sheet=" + rollover.sheetId() + " by=" + request.user() + " fy="
                + rollover.fy());
        response.send(Map.of("removed", rollover.periodIds().size()));
    }
}
