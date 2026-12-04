package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/merge-undo: the steward who made the last merge into the person
 * undoes it on the same sheet-today (see {@link PersonStore#undoMerge}), audits it (PERSON_MERGE_UNDONE name=
 * from=, then the roll-up) and answers with the person restored. Refused, writing nothing, for anyone else, a
 * later day, or a person with no merge to undo.
 */
public class UndoMerge {
    public void undo(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            PersonTransfers transfers, PersonStore store, SettingsStore settings, SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        Person into = transfers.person(sheet, personId);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can undo a merge.");
        }
        PersonStore.MergeRecord last = store.lastMergeInto(sheet, into.id());
        if (last == null || last.undone()) {
            throw new InvalidSheetRequestException("There is no merge into " + into.name() + " to undo.");
        }
        if (!last.madeBy().equals(by)) {
            throw new InvalidSheetRequestException("Only the steward who made the merge can undo it.");
        }
        if (!last.madeOn().equals(sheets.today(sheet))) {
            throw new InvalidSheetRequestException("A merge can be undone only on the day it was made.");
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person back = store.undoMerge(sheet, last);
        audit.record("PERSON_MERGE_UNDONE sheet=" + sheet + " by=" + by + " name=" + back.name() + " from="
                + into.name());
        rollup.report(sheet, by, before);
        response.send(back);
    }
}
