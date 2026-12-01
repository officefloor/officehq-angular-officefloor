package net.officefloor.hq.app.plan;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;

/** Pausing and resuming a plan, as of the sheet's today. Audited as PLAN_PAUSED / PLAN_RESUMED. */
final class PausePlans {
    private PausePlans() {
    }

    static PlanResponse change(boolean pause, String sheetId, String planId, PlanPauseRequest request,
            SheetRepository sheets, PersonRepository people, PlanRepository plans, SettingsRepository settings,
            Audit audit) throws SheetNotFoundException, ViewerRefusedException, InvalidPlanException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        Viewers.refuse(settings, id, request.user());
        long pid;
        try {
            pid = Long.parseLong(planId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("No such plan.");
        }
        PlanResponse plan = plans.find(id, pid).orElseThrow(() -> new InvalidPlanException("No such plan."));
        if (pause == plan.paused()) {
            throw new InvalidPlanException(pause ? "The plan is already paused." : "The plan is not paused.");
        }
        if (pause) {
            plans.pause(id, pid, today);
        } else {
            plans.resume(pid, today);
        }
        String name = people.name(id, plan.personId()).orElse("");
        audit.change(pause ? "PLAN_PAUSED" : "PLAN_RESUMED", id, request.user(), "name=" + name,
                "start=" + plan.start());
        return plans.find(id, pid).orElseThrow();
    }
}
