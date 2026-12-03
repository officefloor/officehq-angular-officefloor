package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** POST /api/sheets/{sheetId}/people/{personId}/claims: add a claim to a person, audit it and answer with it. */
public class CreateClaim {
    public void create(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val ClaimFields fields, ClaimStore store, PeriodStore periods, SheetStore sheets, PersonStore people,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long person = Ids.parse(personId, ClaimStore.NO_PERSON);
        ClaimFields dated = fields.date() != null ? fields
                : new ClaimFields(fields.amount(), sheets.today(sheet), fields.note());
        periods.refuseIfClosed(sheet, dated.date());
        people.refuseIfRetiredBefore(sheet, person, dated.date());
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim added = store.add(sheet, person, dated);
        audit.record("CLAIM_ADDED sheet=" + sheet + " by=" + SignedInUser.name(user) + " person="
                + store.personName(sheet, added.personId()) + " amount=" + added.amount() + " date=" + added.date());
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(added);
    }
}
