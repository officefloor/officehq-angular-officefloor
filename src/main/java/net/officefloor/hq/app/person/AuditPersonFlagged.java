package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the flag (PERSON_FLAGGED with its reason and until-date) in the audit file, once written. */
public class AuditPersonFlagged {

    public void audit(@Val Person person, @Val FlagInput input, @Val Sheet sheet, PersonRepository repository,
            Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        audit.change("PERSON_FLAGGED", sheet.getId(), Audit.user(http), "name=" + person.getName(),
                "reason=" + input.reason(), "until=" + input.until());
    }
}
