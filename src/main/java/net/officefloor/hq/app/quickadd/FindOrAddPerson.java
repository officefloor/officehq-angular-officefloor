package net.officefloor.hq.app.quickadd;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * The person the quick-add is for: the one on the sheet with the name (ignoring case and surrounding
 * spaces), else a new person of grade A, added and audited (PERSON_ADDED, then the figures it moved) as the
 * person form would. Runs only once every check has passed, so a refused quick-add adds no one.
 */
public class FindOrAddPerson {
    static final String GRADE = "A";

    public void find(@Val QuickAddName name, @Val Sheet sheet, PersonRepository people, Rollup rollup,
            Audit audit, HttpServletRequest request, Out<Person> person) {
        Person found = people.findByName(sheet.id(), name.name());
        if (found == null) {
            String user = AuditLine.user(request);
            Figures before = rollup.figures(sheet.id());
            found = people.insert(sheet.id(), name.name(), GRADE, null);
            audit.record(AuditLine.of("PERSON_ADDED", sheet.id(), user,
                    "name=" + found.name(), "grade=" + found.grade()));
            rollup.record(sheet.id(), user, before);
        }
        person.set(found);
    }
}
