package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a waiver before anything is written: a signed-in steward and a loaded sheet. */
public class ValidateWaive {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody WaiveRequest request,
            SettingRepository settings, ClaimRepository repository, Out<ValidWaive> body) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidClaimException("Only a steward can waive a claim's late charge.");
        }
        body.set(new ValidWaive(id, by, repository.today(id)));
    }
}
