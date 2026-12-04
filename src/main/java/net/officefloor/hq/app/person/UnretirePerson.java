package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/unretire: unretire a retired person on the sheet's today, keeping
 * the retirement as a past one (from its date to today); audit it, report the figures that moved and answer with
 * the person. Refused, writing nothing, for anyone not retired.
 */
public class UnretirePerson {
    static final String NOT_RETIRED = "This person is not retired.";

    public void unretire(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            PersonStore store, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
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
        if (person.retiredFrom() == null) {
            throw new InvalidSheetRequestException(NOT_RETIRED);
        }
        LocalDate on = sheets.today(sheet);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person unretired = store.unretire(sheet, id, LocalDate.parse(person.retiredFrom()), on);
        String by = SignedInUser.name(user);
        audit.record("PERSON_UNRETIRED sheet=" + sheet + " by=" + by + " name=" + unretired.name() + " on=" + on);
        rollup.report(sheet, by, before);
        response.send(unretired);
    }
}
