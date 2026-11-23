package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Record the patron named (PATRON_ADDED) in the audit file, once written. */
public class AuditPatronAdded {

    public void audit(@Val Patron patron, @Val Person person, @Val Sheet sheet, PatronRepository patrons,
            PersonRepository people, Audit audit, HttpServletRequest http) {
        patrons.flush(); // a refused write fails here, before anything is audited
        String patronName = people.findById(patron.getPatronId()).map(Person::getName).orElse("");
        audit.change("PATRON_ADDED", sheet.getId(), Audit.user(http), "name=" + person.getName(),
                "patron=" + patronName);
    }
}
