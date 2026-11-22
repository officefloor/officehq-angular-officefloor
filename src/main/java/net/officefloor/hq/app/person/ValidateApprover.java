package net.officefloor.hq.app.person;

import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a request to name a person's approver on a sheet that exists: a user name (blank clears it). */
public class ValidateApprover {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ApproverRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<ApproverChange> out) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPersonException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPersonException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isViewer(id, user)) {
            throw new InvalidPersonException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPersonException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String approver = request.approver() == null ? "" : request.approver().trim();
        if (approver.length() > 200) {
            throw new InvalidPersonException("An approver's name is at most 200 characters");
        }
        if (approver.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidPersonException("An approver is a single user name");
        }
        out.set(new ApproverChange(id, user, approver));
    }
}
