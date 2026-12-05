package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Audits the person as it is after an edit (PERSON_EDITED; terms, those in force on the sheet's today, when any of
 * their terms were recorded); the person goes on to the next step.
 */
public class RecordPersonEdited {
    public Person record(@Parameter Person person, @Val Person before,
            HttpServletRequest request, Audit audit) {
        boolean termsSame = java.util.Objects.equals(person.terms(), before.terms())
                && java.util.Objects.equals(person.baseTerms(), before.baseTerms())
                && java.util.Objects.equals(person.datedTerms(), before.datedTerms());
        boolean recorded = Boolean.TRUE.equals(request.getAttribute(ApplyPerson.TERMS_RECORDED));
        String terms = termsSame && !recorded ? null
                : "terms=" + (person.terms() == null ? "" : person.terms());
        String contact = java.util.Objects.equals(person.contact(), before.contact()) ? null
                : "contact=" + (person.contact() == null ? "" : person.contact());
        audit.record(AuditLine.of("PERSON_EDITED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "grade=" + person.grade(), terms, contact));
        return person;
    }
}
