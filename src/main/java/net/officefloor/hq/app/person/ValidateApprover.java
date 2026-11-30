package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks an approver before anything is written: a loaded sheet, a signed-in user, and a user name of at most 200 characters. */
public class ValidateApprover {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ApproverRequest request,
            SettingRepository settings, PersonRepository repository, Out<ValidApprover> body) throws InvalidPersonException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(),
                InvalidPersonException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String approver = request == null || request.approver() == null ? "" : request.approver().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (approver.length() > 200 || approver.contains(" ")) {
            throw new InvalidPersonException("Enter the approver as a single user name of up to 200 characters.");
        }
        body.set(new ValidApprover(id, by, approver));
    }
}
