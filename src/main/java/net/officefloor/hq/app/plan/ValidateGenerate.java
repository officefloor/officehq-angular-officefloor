package net.officefloor.hq.app.plan;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a generate before anything is written: a signed-in user and a loaded sheet. A viewer's generate
 * makes nothing (it shows 0); an archived sheet is refused by the generate itself, once it would make a
 * claim (one that makes none changes nothing, so it shows 0).
 */
public class ValidateGenerate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody GenerateRequest request,
            SettingRepository settings, PlanRepository repository, Out<ValidGenerate> body) throws InvalidPlanException {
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
