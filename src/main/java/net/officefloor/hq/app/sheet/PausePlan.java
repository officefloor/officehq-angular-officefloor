package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** Pause a plan on the sheet's today; pausing a paused plan is refused. Audited as PLAN_PAUSED. */
public class PausePlan {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestHeader(name = "X-User", required = false) String user, SheetStore store, Audit audit,
            Out<SheetResponse> sheet) throws InvalidSheetException {
        String id = SheetIds.check(sheetId);
        long plid = Claims.id(planId, "No such plan on this sheet.");
        store.ensure(id);
        Viewers.refuse(id, user, store);
        Archives.refuse(id, store);
        sheet.set(PlanPauses.apply(id, plid, true, "PLAN_PAUSED", user, store, audit));
    }
}
