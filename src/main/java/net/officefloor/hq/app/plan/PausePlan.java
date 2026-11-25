package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/plans/{planId}/pause: pause a running plan (paused=true) or resume a
 *  paused one (paused=false) on the sheet's today; pausing a paused plan or resuming a running one is
 *  refused. Writes PLAN_PAUSED or PLAN_RESUMED; returns the sheet's plans. */
public class PausePlan {
    public void pause(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PauseRequest request, SheetStore sheets, SettingsStore settings, ClaimStore claims,
            PlanStore store, Audit audit, ObjectResponse<List<Plan>> response) throws InvalidPlanException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidPlanException("Sign in first.");
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPlanException("Load the sheet first.");
        if (settings.viewer(sheet, user)) throw new InvalidPlanException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidPlanException(Role.ARCHIVED_REFUSED);
        if (request.paused() == null) throw new InvalidPlanException("Say whether to pause or resume.");
        long id;
        try {
            id = Long.parseLong(planId == null ? "" : planId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("No such plan on this sheet.");
        }
        Plan plan = store.find(sheet, id);
        if (plan == null) throw new InvalidPlanException("No such plan on this sheet.");
        String name = "name=" + claims.personName(sheet, plan.personId());
        if (request.paused()) {
            if (plan.paused()) throw new InvalidPlanException("The plan is already paused.");
            store.pause(id, today, user);
            audit.change("PLAN_PAUSED", sheet, user, name, "start=" + plan.start());
        } else {
            if (!plan.paused()) throw new InvalidPlanException("The plan is not paused.");
            store.resume(id, today, user);
            audit.change("PLAN_RESUMED", sheet, user, name, "start=" + plan.start());
        }
        response.send(store.list(sheet));
    }
}
