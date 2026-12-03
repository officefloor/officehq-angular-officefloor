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
 * POST /api/sheets/{sheetId}/people/{personId}/patrons: name another person on the sheet as the
 * person's patron (not themselves, not one already named), audit it and answer with the person.
 */
public class AddPatron {
    public void add(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PatronFields fields, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Person person = store.find(sheet, id);
        if (person == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Person patron = store.find(sheet, fields.patronId());
        if (patron == null) {
            throw new InvalidSheetRequestException("That patron is not on this sheet.");
        }
        Person changed = store.addPatron(sheet, person, patron);
        audit.record("PATRON_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + person.name()
                + " patron=" + patron.name());
        response.send(changed);
    }
}
