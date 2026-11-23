package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;

/** Record the added person in the audit file (once the change is written). */
public class AuditPersonAdded {

    public void audit(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository, Audit audit,
            HttpServletRequest http) {
        repository.flush(); // a refused write fails here, before anything is audited
        List<String> fields = new ArrayList<>(List.of("name=" + request.name(), "grade=" + request.grade()));
        if (request.termDays() != null) {
            fields.add("terms=" + request.termDays());
        }
        if (request.contact() != null) {
            fields.add("contact=" + request.contact());
        }
        audit.change("PERSON_ADDED", sheet.getId(), Audit.user(http), fields.toArray(String[]::new));
    }
}
