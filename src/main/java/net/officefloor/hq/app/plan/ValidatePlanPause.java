package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a pause or resume before anything is written: not a viewer nor an archived sheet, a signed-in
 * user, a loaded sheet, a plan on it, and a plan not already paused (to pause) or paused (to resume).
 */
public class ValidatePlanPause {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @RequestBody PlanPauseRequest request, SettingRepository settings, PlanRepository repository,
            PersonRepository people, Out<ValidPlanPause> body) throws InvalidPlanException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPlanException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPlanException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPlanException("Load the sheet first.");
        }
        boolean pause = request.paused() == null || request.paused();
        repository.lockSheet(id);
        Plan plan;
        try {
            plan = repository.find(id, Long.parseLong(planId == null ? "" : planId.trim()));
        } catch (NumberFormatException e) {
            plan = null;
        }
        if (plan == null) {
            throw new InvalidPlanException("That plan is not on this sheet.");
        }
        if (pause && plan.paused()) {
            throw new InvalidPlanException("The plan is already paused.");
        }
        if (!pause && !plan.paused()) {
            throw new InvalidPlanException("The plan is not paused.");
        }
        var person = people.find(id, plan.personId());
        if (person.isEmpty()) {
            throw new InvalidPlanException("That plan is not on this sheet.");
        }
        body.set(new ValidPlanPause(id, by, pause, plan, person.get().name()));
    }
}
