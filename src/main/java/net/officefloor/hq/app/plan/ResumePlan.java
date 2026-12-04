package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/plans/{planId}/resume: resume a paused plan on the sheet's today. */
public class ResumePlan {
    public void resume(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            PlanStore store, ClaimStore claims,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Plan> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Plan plan = store.find(sheet, PlanStore.id(planId));
        if (plan == null) {
            throw new InvalidSheetRequestException(PlanStore.NO_PLAN);
        }
        if (!plan.paused()) {
            throw new InvalidSheetRequestException("The plan is not paused.");
        }
        store.resume(plan.id(), store.today(sheet));
        audit.record("PLAN_RESUMED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name="
                + claims.personName(sheet, plan.personId()) + " start=" + plan.start());
        response.send(store.find(sheet, plan.id()));
    }
}
