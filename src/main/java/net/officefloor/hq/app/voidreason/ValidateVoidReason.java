package net.officefloor.hq.app.voidreason;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks an add of a void reason before anything is written: a signed-in user, a loaded sheet, a reason
 * that is not blank and not already on the sheet's list. Publishes the checked reason.
 */
public class ValidateVoidReason {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody VoidReasonRequest request,
            SettingRepository settings, VoidReasonRepository repository, Out<ValidVoidReason> reason)
            throws InvalidVoidReasonException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        // The reason goes into one audit field, so it is kept to one line with single spaces.
        String text = request == null || request.reason() == null ? "" : request.reason().trim().replaceAll("\\s+", " ");
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidVoidReasonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidVoidReasonException("Load the sheet first.");
        }
        ViewerGuard.refuse(settings, id, by, InvalidVoidReasonException::new);
        if (text.isEmpty()) {
            throw new InvalidVoidReasonException("Enter a void reason.");
        }
        if (text.length() > 200) {
            throw new InvalidVoidReasonException("Keep the void reason to 200 characters.");
        }
        if (repository.exists(id, text)) {
            throw new InvalidVoidReasonException("That void reason is already on the list.");
        }
        reason.set(new ValidVoidReason(by, id, text));
    }
}
