package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the alias added (PERSON_ALIAS_ADDED) in the audit file, once written. */
public class AuditAliasAdded {

    public void audit(@Val AliasInput input, @Val Person person, @Val Sheet sheet, PersonRepository people,
            Audit audit, HttpServletRequest http) {
        people.flush(); // a refused write fails here, before anything is audited
        audit.change("PERSON_ALIAS_ADDED", sheet.getId(), Audit.user(http), "name=" + person.getName(),
                "alias=" + input.alias());
    }
}
