package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the edited person in the audit file, once every rule has let the edit through. */
public class RecordPersonEdited {
    public void record(@Val PersonRequest request, @Val Person person, @Val PersonResponse edited, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        String before = person.terms() == null ? "" : person.terms().toString();
        audit.record("PERSON_EDITED sheet=" + person.sheetId() + " by=" + request.user() + " name="
                + edited.name() + " grade=" + edited.grade()
                + (edited.terms().equals(before) ? "" : " terms=" + edited.terms())
                + (edited.contact().equals(person.contact() == null ? "" : person.contact()) ? "" : " contact=" + edited.contact()));
        rollup.record(person.sheetId(), request.user());
    }
}
