package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/hold: put a person on hold, or take them off it again;
 * audit it, report the figures that moved and answer with them.
 */
public class HoldPerson {
    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            PersonStore store, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, Rollup rollup, ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person changed = store.toggleHold(sheet, id);
        if (changed == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        String by = SignedInUser.name(user);
        audit.record((changed.held() ? "PERSON_HELD" : "PERSON_RELEASED") + " sheet=" + sheet + " by=" + by
                + " name=" + changed.name());
        rollup.report(sheet, by, before);
        response.send(changed);
    }
}
