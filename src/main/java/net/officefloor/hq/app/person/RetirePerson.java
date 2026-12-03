package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/people/{personId}/retire: retire a person from a date, audit it and answer with them. */
public class RetirePerson {
    public void retire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val RetireFields fields, PersonStore store, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        LocalDate from = fields.from() != null ? fields.from() : sheets.today(sheet);
        Person retired = store.retire(sheet, id, from);
        if (retired == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        audit.record("PERSON_RETIRED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + retired.name()
                + " from=" + retired.retiredFrom());
        response.send(retired);
    }
}
