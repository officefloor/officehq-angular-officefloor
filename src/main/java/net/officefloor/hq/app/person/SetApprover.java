package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/sheets/{sheetId}/people/{personId}/approver: name the user who may approve or reject the
 *  person's PENDING claims as a steward may (a blank name clears it), and return the person. A viewer,
 *  or any change on an archived sheet, is refused. */
public class SetApprover {
    public void set(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody ApproverRequest request, PersonStore store, Audit audit, SettingsStore roles,
            ObjectResponse<Person> response) throws InvalidPersonException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String approver = request == null || request.approver() == null ? "" : request.approver().trim();
        if (user.isEmpty()) throw new InvalidPersonException("Sign in first.");
        if (roles.viewer(sheet, user)) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        if (approver.length() > 200) throw new InvalidPersonException("The approver's name is too long.");
        if (approver.chars().anyMatch(Character::isWhitespace))
            throw new InvalidPersonException("Enter the approver as a single user name.");
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("No such person on this sheet.");
        }
        Person saved = store.approver(sheet, id, approver.isEmpty() ? null : approver);
        if (saved == null) throw new InvalidPersonException("No such person on this sheet.");
        audit.change("APPROVER_SET", sheet, user, "name=" + saved.name(), "user=" + approver);
        response.send(saved);
    }
}
