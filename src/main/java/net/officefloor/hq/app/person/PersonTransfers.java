package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.asof.AsOfHistory;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetStore;
import org.springframework.stereotype.Service;

/**
 * The transfer rules (see {@link PersonStore#transfer}), shared by a transfer and by undoing one. This sheet
 * audits PERSON_TRANSFERRED name= to= and its roll-up; the other sheet PERSON_TRANSFERRED name= from= and its
 * roll-up. Refused, writing nothing, for anyone but a steward, a retired person, this sheet's own id, or an
 * archived sheet. When a person on the other sheet already has their name or an alias (as names are
 * compared), the arriving person is merged into them as a merge does, and the other sheet also audits
 * PERSON_MERGED from= into= (refused when that person is retired); otherwise a contact already on the other
 * sheet is refused.
 */
@Service
public class PersonTransfers {
    private final PersonStore store;
    private final ClaimStore claims;
    private final SettingsStore settings;
    private final AsOfHistory history;
    private final SheetStore sheets;
    private final Audit audit;
    private final Rollup rollup;

    public PersonTransfers(PersonStore store, ClaimStore claims, SettingsStore settings, AsOfHistory history,
            SheetStore sheets, Audit audit, Rollup rollup) {
        this.store = store;
        this.claims = claims;
        this.settings = settings;
        this.history = history;
        this.sheets = sheets;
        this.audit = audit;
        this.rollup = rollup;
    }

    /** The person of this id on the sheet, refused when the id is not a person there. */
    public Person person(String sheet, String personId) throws InvalidSheetRequestException {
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
        return person;
    }

    /** Transfer the person on the sheet to the other sheet; answers with them as they now are there. */
    public Person transfer(String sheet, String by, Person person, String to) throws InvalidSheetRequestException {
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can transfer a person.");
        }
        if (person.retiredFrom() != null) {
            throw new InvalidSheetRequestException("A retired person cannot be transferred.");
        }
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
        return moved;
    }

    /**
     * Undo the transfer that brought the person to this sheet: only a steward, only on the sheet-today they
     * arrived. They are transferred back to the sheet they came from by exactly the transfer rules and lines,
     * then this sheet audits PERSON_TRANSFER_UNDONE name= to= and its roll-up since before the undo.
     */
    public Person undo(String sheet, String by, Person person) throws InvalidSheetRequestException {
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can undo a transfer.");
        }
        java.time.LocalDate arrived = store.arrivedOn(sheet, person.id());
        String from = person.origin();
        if (arrived == null || from == null || from.isBlank()) {
            throw new InvalidSheetRequestException("This person did not arrive by transfer.");
        }
        if (!arrived.equals(sheets.today(sheet))) {
            throw new InvalidSheetRequestException("A transfer can be undone only on the day the person arrived.");
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person back = transfer(sheet, by, person, from);
        audit.record("PERSON_TRANSFER_UNDONE sheet=" + sheet + " by=" + by + " name=" + person.name() + " to=" + from);
        rollup.report(sheet, by, before);
        return back;
    }
}
