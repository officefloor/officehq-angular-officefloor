package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the edited person in the audit file, once every rule has let the edit through. */
public class RecordPersonEdited {
    public void record(@Val PersonRequest request, @Val Person person, @Val PersonResponse edited, @Val TermsChanged terms,
            Audit audit, net.officefloor.hq.app.Rollup rollup) {
        write(request.user(), person, edited, terms.changed(), audit, rollup);
    }

    /**
     * Writes the PERSON_EDITED record and the rollup that follows it; shared with the import. The terms
     * (those in force on the sheet's today) are given when the edit recorded any terms of the person's own.
     */
    static void write(String user, Person person, PersonResponse edited, boolean termsChanged, Audit audit,
            net.officefloor.hq.app.Rollup rollup) {
        audit.record("PERSON_EDITED sheet=" + person.sheetId() + " by=" + user + " name="
                + edited.name() + " grade=" + edited.grade()
                + (termsChanged ? " terms=" + edited.terms() : "")
                + (edited.contact().equals(person.contact() == null ? "" : person.contact()) ? "" : " contact=" + edited.contact()));
        rollup.record(person.sheetId(), user);
    }
}
