package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the merge undone (PERSON_MERGE_UNDONE): the person restored and the person they had been merged into. */
public class AuditPersonMergeUndone {

    public void audit(@Val Merger merger, @Val Sheet sheet, Audit audit, HttpServletRequest http) {
        audit.change("PERSON_MERGE_UNDONE", sheet.getId(), Audit.user(http), "name=" + merger.from(),
                "from=" + merger.into());
    }
}
