package net.officefloor.hq.app.statement;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/statement: take the person's statement, audit it and
 * answer with the person and their claims as bound by it.
 */
public class TakeStatement {
    public void take(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            StatementStore store, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            Audit audit, Rollup rollup, ObjectResponse<StatementResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(StatementStore.NO_PERSON);
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        StatementStore.Taken taken = store.take(sheet, id);
        audit.record("STATEMENT sheet=" + sheet + " by=" + SignedInUser.name(user) + " name="
                + taken.result().person().name() + " due-total="
                + (taken.dueTotal() == null ? "n/a" : taken.dueTotal().setScale(2).toPlainString()) + " claims="
                + taken.claims());
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(taken.result());
    }
}
