package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Check an approver change: a viewer may not make it, and the approver is a single user name (blank: none). */
public class ValidateApprover {
    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository settings,
            @RequestBody @Valid ApproverRequest request, Out<ValidApprover> body)
            throws InvalidPersonException, ViewerRefusedException {
        String id = sheetId.trim();
        String user = request.user().trim();
        Viewers.refuse(settings, id, user);
        String approver = request.approver() == null ? "" : request.approver().trim();
        if (approver.length() > 200) {
            throw new InvalidPersonException("An approver's name is at most 200 characters.");
        }
        if (approver.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidPersonException("An approver is a single user name.");
        }
        body.set(new ValidApprover(user, approver.isEmpty() ? null : approver));
    }
}
