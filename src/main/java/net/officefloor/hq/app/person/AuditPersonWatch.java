package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record PERSON_WATCHED or PERSON_UNWATCHED in the audit file, once written. */
public class AuditPersonWatch {

    public void audit(@Val Person person, @Val WatchChange change, @Val Sheet sheet, PersonWatchRepository watches,
            Audit audit, HttpServletRequest http) {
        watches.flush(); // a refused write fails here, before anything is audited
        audit.change(change.watching() ? "PERSON_WATCHED" : "PERSON_UNWATCHED", sheet.getId(), Audit.user(http),
                "name=" + person.getName());
    }
}
