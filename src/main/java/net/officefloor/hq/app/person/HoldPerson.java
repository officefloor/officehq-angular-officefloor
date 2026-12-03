package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/hold: add a hold on a person from a date (blank: the
 * sheet's today) to an optional date; audit it, report the figures that moved and answer with them.
 */
public class HoldPerson {
    static final String TO_BEFORE_FROM = "A hold cannot end before it starts.";

    public void hold(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val HoldFields fields, PersonStore store, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, Rollup rollup, ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        LocalDate from = fields.from() != null ? fields.from() : sheets.today(sheet);
        if (fields.to() != null && fields.to().isBefore(from)) {
            throw new InvalidSheetRequestException(TO_BEFORE_FROM);
        }
        if (store.find(sheet, id) == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person changed = store.addHold(sheet, id, from, fields.to());
        String by = SignedInUser.name(user);
        audit.record("PERSON_HELD sheet=" + sheet + " by=" + by + " name=" + changed.name() + " from=" + from);
        rollup.report(sheet, by, before);
        response.send(changed);
    }
}
