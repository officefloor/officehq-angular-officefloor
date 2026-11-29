package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the move in the audit file once every rule has let it through. */
public class RecordPersonMoved {
    public void record(@Val ValidMove request, @Val Person person, @Val PersonMoved moved, Audit audit) {
        audit.record("PERSON_MOVED sheet=" + person.sheetId() + " by=" + request.user() + " name=" + person.name()
                + " position=" + moved.position());
    }
}
