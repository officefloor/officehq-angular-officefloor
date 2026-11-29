package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the named patron (PATRON_ADDED) in the audit file, once every rule has let it through. */
public class RecordPatronAdded {
    public void record(@Val ValidPatron request, @Val PatronsResponse patrons, Audit audit) {
        audit.record("PATRON_ADDED sheet=" + request.sheetId() + " by=" + request.user() + " name="
                + patrons.name() + " patron=" + patrons.patronName());
    }
}
