package net.officefloor.hq.app.statement;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * DELETE /api/sheets/{sheetId}/people/{personId}/statement: a steward cancels the person's last
 * statement; audit it (STATEMENT_CANCELLED) and answer with the person and their claims now.
 */
public class CancelStatement {
    public void cancel(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            StatementStore store, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<StatementResult> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException(
                    "Your role (" + settings.role(sheet, by) + ") may not cancel a statement.");
        }
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(StatementStore.NO_PERSON);
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        StatementStore.Cancelled cancelled = store.cancel(sheet, id);
        audit.record("STATEMENT_CANCELLED sheet=" + sheet + " by=" + by + " name="
                + cancelled.result().person().name() + " due-total="
                + (cancelled.dueTotal() == null ? "n/a" : cancelled.dueTotal().setScale(2).toPlainString()));
        rollup.report(sheet, by, before);
        response.send(cancelled.result());
    }
}
