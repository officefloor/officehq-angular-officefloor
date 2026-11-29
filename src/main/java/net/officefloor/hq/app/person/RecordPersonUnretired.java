package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the unretirement in the audit file, then the figures it moved, once every rule has let it through. */
public class RecordPersonUnretired {
    public void record(@Val ValidUnretire request, @Val Person person, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record("PERSON_UNRETIRED sheet=" + person.sheetId() + " by=" + request.user() + " name="
                + person.name() + " on=" + request.on());
        rollup.record(person.sheetId(), request.user());
    }
}
