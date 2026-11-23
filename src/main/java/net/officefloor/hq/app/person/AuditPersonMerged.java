package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the merge (PERSON_MERGED) in the audit file, once written. */
public class AuditPersonMerged {

    public void audit(@Val Merger merger, @Val Sheet sheet, PersonRepository people, Audit audit,
            HttpServletRequest http) {
        people.flush(); // a refused write fails here, before anything is audited
        audit.change("PERSON_MERGED", sheet.getId(), Audit.user(http), "from=" + merger.from(),
                "into=" + merger.into());
    }
}
