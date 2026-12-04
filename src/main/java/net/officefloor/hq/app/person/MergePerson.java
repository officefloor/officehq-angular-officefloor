package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/{personId}/merge: a steward merges the person into another person on
 * the sheet (see {@link PersonStore#merge}), audits it (PERSON_MERGED, then the roll-up) and answers with
 * the person merged into. Refused, writing nothing, for anyone but a steward, the same person, or when
 * either of them is retired.
 */
public class MergePerson {
    public void merge(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val MergeFields fields, PersonStore store, SettingsStore settings,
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
            throw new InvalidSheetRequestException("Only a steward can merge people.");
        }
        Person from = store.find(sheet, id);
        if (from == null) {
            throw new InvalidSheetRequestException(PersonStore.NO_PERSON);
        }
        Person into = store.find(sheet, fields.intoId());
        if (into == null) {
            throw new InvalidSheetRequestException("The person to merge into is not on this sheet.");
        }
        if (from.id() == into.id()) {
            throw new InvalidSheetRequestException("A person cannot be merged into themselves.");
        }
        if (from.retiredFrom() != null || into.retiredFrom() != null) {
            throw new InvalidSheetRequestException("A retired person cannot be merged.");
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person merged = store.merge(sheet, from, into, by);
        audit.record("PERSON_MERGED sheet=" + sheet + " by=" + by + " from=" + from.name() + " into=" + into.name());
        rollup.report(sheet, by, before);
        response.send(merged);
    }
}
