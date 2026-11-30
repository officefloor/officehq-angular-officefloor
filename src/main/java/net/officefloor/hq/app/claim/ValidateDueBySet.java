package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a due-by set before anything is written: a signed-in steward on a loaded sheet, and a valid date.
 */
public class ValidateDueBySet {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody DueBySetRequest request,
            SettingRepository settings, ClaimRepository repository, Out<ValidDueBySet> body)
            throws InvalidClaimException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidClaimException("Only a steward can set a claim's due-by.");
        }
        String text = request.dueBy() == null ? "" : request.dueBy().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Enter the due-by date.");
        }
        LocalDate dueBy;
        try {
            dueBy = LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The due-by must be a date (yyyy-mm-dd).");
        }
        body.set(new ValidDueBySet(id, by, dueBy));
    }
}
