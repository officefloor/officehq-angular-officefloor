package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a re-date before anything is written: a signed-in user who is a steward on a loaded sheet,
 * and a new date as yyyy-mm-dd.
 */
public class ValidateRedate {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RedateRequest request,
            SettingRepository settings, ClaimRepository repository, Out<ValidRedate> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(),
                InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String date = request == null || request.date() == null ? "" : request.date().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidClaimException("Only a steward can re-date a claim.");
        }
        LocalDate to;
        try {
            to = LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("Enter the claim's new date as yyyy-mm-dd.");
        }
        body.set(new ValidRedate(id, by, to));
    }
}
