package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added person in the audit file, once every rule has let the add through. */
public class RecordPersonAdded {
    public void record(@Val PersonRequest request, @Val Person person, Audit audit) {
        audit.record("PERSON_ADDED sheet=" + person.sheetId() + " by=" + request.user() + " name="
                + person.name() + " grade=" + person.grade());
    }
}
