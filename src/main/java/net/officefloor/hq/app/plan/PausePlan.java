package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Pause a running plan or resume a paused one, on the sheet's today. Pausing a paused plan or resuming a
 * running one is refused and writes nothing.
 */
public class PausePlan {
    public void pause(@PathVariable("sheetId") String sheetId, @PathVariable("planId") long planId,
            @RequestBody PlanPauseRequest request, SheetRepository sheets, SettingRepository settings,
            ClaimRepository claims, PlanRepository plans, Audit audit, ObjectResponse<List<PlanResponse>> response)
            throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        LocalDate today = sheets.today(id);
        if (today == null) throw new InvalidSheetException("Load the sheet first.");
        plans.lockSheet(id);
        PlanResponse plan = plans.list(id).stream().filter(p -> p.id() == planId).findFirst().orElse(null);
        if (plan == null) throw new InvalidSheetException("No such plan.");
        String personName = claims.personName(id, plan.personId());
        boolean pause = request.paused() == null || request.paused();
        if (pause) {
            if (plan.paused()) throw new InvalidSheetException("The plan is already paused.");
            plans.pause(id, planId, today);
        } else {
            if (!plan.paused()) throw new InvalidSheetException("The plan is not paused.");
            plans.resume(planId, today);
        }
        audit.record((pause ? "PLAN_PAUSED" : "PLAN_RESUMED") + " sheet=" + id + " by=" + by + " name=" + personName
                + " start=" + plan.start());
        response.send(plans.list(id));
    }
}
