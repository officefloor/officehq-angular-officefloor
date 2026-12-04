package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/transfer: a steward transfers the person to another sheet
 * by id (see {@link PersonStore#transfer}). This sheet audits PERSON_TRANSFERRED name= to= and its
 * roll-up; the other sheet PERSON_TRANSFERRED name= from= and its roll-up. Answers with the person as they
 * now are on the other sheet. Refused, writing nothing, for anyone but a steward, a retired person, this
 * sheet's own id, or an archived sheet. When a person on the other sheet already has their name or an alias
 * (as names are compared), the arriving person is merged into them as a merge does, and the other sheet
 * also audits PERSON_MERGED from= into= (refused when that person is retired); otherwise a contact already
 * on the other sheet is refused.
 */
public class TransferPerson {
    public void transfer(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val TransferFields fields, PersonStore store, ClaimStore claims, SettingsStore settings, AsOfHistory history,
            net.officefloor.hq.app.sheet.SheetStore sheets,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Person> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        long id;
        try {
            id = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can transfer a person.");
        }
        Person person = store.find(sheet, id);
        if (person == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        if (person.retiredFrom() != null) {
            throw new InvalidSheetRequestException("A retired person cannot be transferred.");
        }
        String to = fields.toSheet();
        if (to.equals(sheet)) {
            throw new InvalidSheetRequestException("Choose another sheet to transfer to.");
        }
        if (sheets.exists(to) && settings.isArchived(to)) {
            throw new InvalidSheetRequestException("The sheet " + to + " is archived: nothing on it can be changed.");
        }
        // a person already there by name or alias is merged into, as a merge does; else no clash is allowed
        Person into = store.transferMatch(to, person);
        if (into == null) {
            store.refuseTransferClash(to, person);
        } else if (into.retiredFrom() != null) {
            throw new InvalidSheetRequestException("A retired person cannot be merged.");
        }
        // the other sheet's history is kept before it changes, as every change to a sheet keeps it
        history.beforeChange(to);
        Rollup.Snapshot beforeHere = rollup.snapshot(sheet);
        Rollup.Snapshot beforeThere = rollup.snapshot(to);
        Person moved = into == null ? store.transfer(sheet, person, to, claims)
                : store.transferMerging(sheet, person, to, into, claims);
        audit.record("PERSON_TRANSFERRED sheet=" + sheet + " by=" + by + " name=" + person.name() + " to=" + to);
        rollup.report(sheet, by, beforeHere);
        audit.record("PERSON_TRANSFERRED sheet=" + to + " by=" + by + " name=" + person.name() + " from=" + sheet);
        if (into != null) {
            audit.record("PERSON_MERGED sheet=" + to + " by=" + by + " from=" + person.name() + " into=" + into.name());
        }
        rollup.report(to, by, beforeThere);
        response.send(moved);
    }
}
