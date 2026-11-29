package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a generate before anything is written: not a viewer nor an archived sheet, a signed-in user and a loaded sheet. */
public class ValidateGenerate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateRequest request,
            SettingRepository settings, PlanRepository repository, Out<ValidGenerate> body) throws InvalidPlanException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPlanException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPlanException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPlanException("Load the sheet first.");
        }
        body.set(new ValidGenerate(id, by));
    }
}
