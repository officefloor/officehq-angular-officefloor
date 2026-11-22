package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind a generate on a sheet that exists, by someone signed in who may change it. */
public class ValidatePlanGenerate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PlanGenerateRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<PlanGenerate> out) throws InvalidPlanException {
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
        out.set(new PlanGenerate(id, request.user().trim()));
    }
}
