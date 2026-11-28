package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Set a person's approver: a user who may approve or reject the person's PENDING claims as a steward may
 * (blank clears it). A refusal writes nothing. Responds with the person.
 */
public class SetApprover {
    public void set(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody ApproverRequest request, SheetRepository sheets, PersonRepository people, Audit audit,
            SettingRepository settings, ObjectResponse<PersonResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such person.");
        }
        PersonResponse person = people.find(id, pid);
        if (person == null) throw new InvalidSheetException("No such person.");
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.length() > 200) throw new InvalidSheetException("The approver's name is too long.");
        if (user.chars().anyMatch(Character::isWhitespace))
            throw new InvalidSheetException("The approver must be a single user name.");
        people.setApprover(id, pid, user.isEmpty() ? null : user);
        audit.record("APPROVER_SET sheet=" + id + " by=" + by + " name=" + person.name() + " user=" + user);
        PersonResponse saved = people.find(id, pid);
        response.send(saved != null ? saved : person);
    }
}
