package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the undone merge (PERSON_MERGE_UNDONE name= from=); the person restored goes on. */
public class RecordPersonMergeUndone {
    public Person record(@Parameter PersonMergeUndone undone, HttpServletRequest request, Audit audit) {
        Person restored = undone.restored();
        audit.record(AuditLine.of("PERSON_MERGE_UNDONE", restored.sheetId(), AuditLine.user(request),
                "name=" + restored.name(), "from=" + undone.from().name()));
        return restored;
    }
}
