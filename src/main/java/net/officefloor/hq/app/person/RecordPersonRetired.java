package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the retirement in the audit file, then the figures it moved, once every rule has let it through. */
public class RecordPersonRetired {
    public void record(@Val ValidRetire request, @Val Person person, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record("PERSON_RETIRED sheet=" + person.sheetId() + " by=" + request.user() + " name="
                + person.name() + " from=" + request.from());
        rollup.record(person.sheetId(), request.user());
    }
}
