package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the merge (PERSON_MERGED from= into=); the person merged into goes on. */
public class RecordPersonMerged {
    public Person record(@Parameter PersonMerged merged, HttpServletRequest request, Audit audit) {
        Person into = merged.into();
        audit.record(AuditLine.of("PERSON_MERGED", into.sheetId(), AuditLine.user(request),
                "from=" + merged.from().name(), "into=" + into.name()));
        return into;
    }
}
