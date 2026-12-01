package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Resume a plan as of the sheet's today; see PausePlans. */
public class ResumePlan {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @Val PlanPauseRequest request, SheetRepository sheets, PersonRepository people, PlanRepository plans,
            SettingsRepository settings, Audit audit, Out<PlanResponse> plan)
            throws SheetNotFoundException, ViewerRefusedException, InvalidPlanException {
        plan.set(PausePlans.change(false, sheetId, planId, request, sheets, people, plans, settings, audit));
    }
}
