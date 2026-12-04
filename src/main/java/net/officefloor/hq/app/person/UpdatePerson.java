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

/** PUT /api/sheets/{sheetId}/people/{personId}: change a person, audit it and answer with them. */
public class UpdatePerson {
    public void update(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonFields fields, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Person> response)
            throws InvalidSheetRequestException, PersonConflictException {
        String sheet = SheetIds.check(sheetId);
        long id;
        try {
            id = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetRequestException("No such person on this sheet.");
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Person was = store.find(sheet, id);
        String termsWere = store.termsRecord(sheet, id);
        Person updated = store.update(sheet, id, fields);
        if (updated == null) {
            throw new InvalidSheetRequestException("No such person on this sheet.");
        }
        // a save giving terms other than those in force names the terms, even when nothing recorded moved
        boolean termsChanged = !termsWere.equals(store.termsRecord(sheet, id))
                || (was != null && !java.util.Objects.equals(was.terms(), fields.terms()));
        audit.record(edited(sheet, SignedInUser.name(user), was, updated, fields, termsChanged));
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(updated);
    }

    /** The PERSON_EDITED record of a change to a person: terms and contact only when they changed. */
    static String edited(String sheet, String by, Person was, Person updated, PersonFields fields) {
        return edited(sheet, by, was, updated, fields, false);
    }

    /**
     * The PERSON_EDITED record of a change to a person: the terms (those in force on the sheet's today) when they,
     * or the terms recorded for the person (termsChanged), changed; the contact only when it changed.
     */
    static String edited(String sheet, String by, Person was, Person updated, PersonFields fields, boolean termsChanged) {
        return "PERSON_EDITED sheet=" + sheet + " by=" + by + " name=" + updated.name()
                + " grade=" + updated.grade()
                + (was == null || (!termsChanged && java.util.Objects.equals(was.terms(), updated.terms())) ? ""
                        : " terms=" + (updated.terms() == null ? "" : updated.terms()))
                + (was == null || java.util.Objects.equals(was.contact(), fields.contact()) ? ""
                        : " contact=" + (fields.contact() == null ? "" : fields.contact()));
    }
}
