package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * One change: every person is checked against the sheet (and its tree) before any is added, so a refused import
 * stores nothing and audits nothing. Then each is added in order, as the person form adds them.
 */
public class BuildImportPeople {
    public void build(@PathVariable("sheetId") String sheetId, @Val ValidImportPeople request, SheetRepository sheets,
            PersonRepository people, Audit audit, Rollup rollup, Out<ImportedPeople> out)
            throws SheetNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            throw new SheetNotFoundException(id);
        }
        for (int i = 0; i < request.people().size(); i++) {
            PersonRequest p = request.people().get(i);
            if (people.nameTaken(id, p.name(), null)) {
                throw new InvalidPersonException(p.name() + ": " + InvalidPersonException.nameInUse().getMessage());
            }
            if (people.contactInUse(id, p.contact(), null)) {
                throw new InvalidPersonException(p.name() + ": " + InvalidPersonException.contactInUse().getMessage());
            }
        }
        List<PersonResponse> added = new ArrayList<>();
        for (PersonRequest p : request.people()) {
            added.add(BuildPerson.add(id, p, people, audit, rollup));
        }
        out.set(new ImportedPeople(added.size(), List.copyOf(added)));
    }
}
