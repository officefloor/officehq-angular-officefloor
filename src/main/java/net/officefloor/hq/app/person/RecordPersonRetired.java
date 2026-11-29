package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the retirement in the audit file, once every rule has let it through. */
public class RecordPersonRetired {
    public void record(@Val ValidRetire request, @Val Person person, Audit audit) {
        audit.record("PERSON_RETIRED sheet=" + person.sheetId() + " by=" + request.user() + " name="
                + person.name() + " from=" + request.from());
    }
}
