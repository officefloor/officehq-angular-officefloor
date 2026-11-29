package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a deferral before anything is written: a loaded sheet, a signed-in user, a date after the sheet's today. */
public class ValidateDefer {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody DeferRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles,
            ClaimRepository repository, Out<ValidDefer> body) throws InvalidClaimException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidClaimException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String until = request == null || request.until() == null ? "" : request.until().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidClaimException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidClaimException("Load the sheet first.");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(until);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("Enter the date to defer the claim until as yyyy-mm-dd.");
        }
        LocalDate today = repository.today(id);
        if (!date.isAfter(today)) {
            throw new InvalidClaimException("Defer the claim to a date after the sheet's today (" + today + ").");
        }
        body.set(new ValidDefer(id, by, date));
    }
}
