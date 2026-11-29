package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Adds a person per checked line, in the order pasted, in the one transaction, each exactly as the
 * person form would: the add, then its PERSON_ADDED record and the rollup it moved, before the next
 * line is added. Every line has already passed every rule, so only an import that goes through is recorded.
 */
public class AddImportedPeople {
    public void add(@Val ValidImport request, PersonRepository repository, Audit audit, Rollup rollup,
            Out<ImportedPeople> added) {
        List<Person> list = new ArrayList<>();
        for (PersonRequest p : request.people()) {
            Person person = repository.insert(request.sheetId(), p.name(), p.grade(),
                    p.terms().isEmpty() ? null : Integer.valueOf(p.terms()),
                    p.contact().isEmpty() ? null : p.contact(), p.user());
            RecordPersonAdded.write(p, person, audit, rollup);
            list.add(person);
        }
        added.set(new ImportedPeople(List.copyOf(list)));
    }
}
