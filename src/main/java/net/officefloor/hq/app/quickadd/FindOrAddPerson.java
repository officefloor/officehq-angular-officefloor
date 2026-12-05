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
 * spaces), else a new person of the sheet's default grade (A when none is set; refused when the name is
 * already used on another sheet of the sheet's tree), added and audited (PERSON_ADDED, then the figures it moved) as the
 * person form would. Runs only once every check has passed, so a refused quick-add adds no one.
 */
public class FindOrAddPerson {
    public void find(@Val QuickAddName name, @Val Sheet sheet, PersonRepository people, Rollup rollup,
            Audit audit, HttpServletRequest request, Out<Person> person,
            net.officefloor.hq.app.sheet.SheetRepository sheets,
            net.officefloor.hq.app.setting.SettingsRepository settings) throws net.officefloor.hq.app.person.InvalidPersonException {
        Person found = people.findByName(sheet.id(), name.name());
        if (found == null) {
            if (people.nameInSheets(sheets.tree(sheet.id()), name.name(), null)) {
                throw new net.officefloor.hq.app.person.InvalidPersonException(
                        "The name \"" + name.name() + "\" is already in use in this sheet's tree.");
            }
            String user = AuditLine.user(request);
            Figures before = rollup.figures(sheet.id());
            found = people.insert(sheet.id(), name.name(), settings.defaultGradeOrA(sheet.id()), null);
            audit.record(AuditLine.of("PERSON_ADDED", sheet.id(), user,
                    "name=" + found.name(), "grade=" + found.grade()));
            rollup.record(sheet.id(), user, before);
        }
        person.set(found);
    }
}
