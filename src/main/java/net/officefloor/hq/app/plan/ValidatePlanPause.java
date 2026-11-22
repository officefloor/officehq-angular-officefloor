package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind a pause or resume of a plan on a sheet that exists, by someone signed in who may change it. */
public class ValidatePlanPause {
    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("planId") String planId,
            @PathVariable("action") String action, @RequestBody PlanPauseRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<PlanPauseChange> out) throws InvalidPlanException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPlanException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPlanException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidPlanException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPlanException(SettingsRepository.ARCHIVED_REFUSED);
        }
        boolean pause;
        if ("pause".equals(action)) {
            pause = true;
        } else if ("resume".equals(action)) {
            pause = false;
        } else {
            throw new InvalidPlanException("Pause or resume a plan");
        }
        long plan;
        try {
            plan = Long.parseLong(planId == null ? "" : planId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPlanException("No such plan");
        }
        out.set(new PlanPauseChange(id, request.user().trim(), plan, pause));
    }
}
