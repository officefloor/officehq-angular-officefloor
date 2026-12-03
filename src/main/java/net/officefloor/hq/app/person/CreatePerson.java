package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/people: add a person, audit it and answer with them. */
public class CreatePerson {
    public void create(@PathVariable("sheetId") String sheetId, @Val PersonFields fields, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person added = store.add(sheet, fields);
        audit.record("PERSON_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " name=" + added.name()
                + " grade=" + added.grade() + (added.terms() == null ? "" : " terms=" + added.terms())
                + (added.contact() == null ? "" : " contact=" + added.contact()));
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(added);
    }
}
