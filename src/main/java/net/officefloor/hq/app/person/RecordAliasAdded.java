package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.section.clazz.Parameter;

/** Audits the alias added (PERSON_ALIAS_ADDED name= alias=); the person goes on. */
public class RecordAliasAdded {
    public Person record(@Parameter AliasAdded added, HttpServletRequest request, Audit audit) {
        Person person = added.person();
        audit.record(AuditLine.of("PERSON_ALIAS_ADDED", person.sheetId(), AuditLine.user(request),
                "name=" + person.name(), "alias=" + added.alias()));
        return person;
    }
}
