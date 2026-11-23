package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the edited person in the audit file (once the change is written). */
public class AuditPersonEdited {

    public void audit(@Val Person person, @Val TermsChange terms, @Val ContactChange contact, @Val Sheet sheet,
            PersonRepository repository, Audit audit, HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        List<String> fields = new ArrayList<>(List.of("name=" + person.getName(),
                "grade=" + person.gradeOn(sheet.getToday())));
        if (terms.changed()) {
            fields.add("terms=" + (terms.terms() == null ? "" : terms.terms()));
        }
        if (contact.changed()) {
            fields.add("contact=" + (contact.contact() == null ? "" : contact.contact()));
        }
        audit.change("PERSON_EDITED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
