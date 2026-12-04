package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/people/{personId}/approver: set the user who may approve or reject the person's
 * PENDING claims as a steward may (blank: none); audit it and answer with the person.
 */
public class SetApprover {
    public void set(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ApproverFields fields, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Person changed = store.setApprover(sheet, id, fields.user());
        if (changed == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        audit.record("APPROVER_SET sheet=" + sheet + " by=" + by + " name=" + changed.name()
                + " user=" + (fields.user() == null ? "" : fields.user()));
        response.send(changed);
    }
}
