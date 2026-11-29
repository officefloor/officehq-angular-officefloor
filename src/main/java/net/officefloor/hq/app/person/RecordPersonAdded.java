package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added person in the audit file, once every rule has let the add through. */
public class RecordPersonAdded {
    public void record(@Val PersonRequest request, @Val Person person, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        write(request, person, audit, rollup);
    }

    /** Writes the PERSON_ADDED record and the rollup that follows it; shared with the import. */
    static void write(PersonRequest request, Person person, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record("PERSON_ADDED sheet=" + person.sheetId() + " by=" + request.user() + " name="
                + person.name() + " grade=" + person.grade()
                + (person.terms() == null ? "" : " terms=" + person.terms())
                + (person.contact() == null ? "" : " contact=" + person.contact()));
        rollup.record(person.sheetId(), request.user());
    }
}
