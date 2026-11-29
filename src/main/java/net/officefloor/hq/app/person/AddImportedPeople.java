package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Takes each checked line, in the order pasted, in the one transaction. A line naming a person on the
 * sheet updates them as the person form's edit would: their grade recorded from the sheet's today
 * (when it changes), their terms and contact set when the line gives them, then the PERSON_EDITED
 * record and the rollup it moved. Any other line adds a person as the person form would, with its
 * PERSON_ADDED record and rollup. Every line has already passed every rule, so only an import that
 * goes through is recorded.
 */
public class AddImportedPeople {
    public void add(@Val ValidImport request, PersonRepository repository, Audit audit, Rollup rollup,
            Out<ImportedPeople> added) {
        List<Person> list = new ArrayList<>();
        List<PersonResponse> updated = new ArrayList<>();
        for (ImportLine line : request.lines()) {
            PersonRequest p = line.person();
            if (line.updates() != null) {
                updated.add(update(request.sheetId(), line.updates(), p, repository, audit, rollup));
                continue;
            }
            Person person = repository.insert(request.sheetId(), p.name(), p.grade(),
                    p.terms().isEmpty() ? null : Integer.valueOf(p.terms()),
                    p.contact().isEmpty() ? null : p.contact(), null, p.user());
            RecordPersonAdded.write(p, person, audit, rollup);
            list.add(person);
        }
        added.set(new ImportedPeople(List.copyOf(list), List.copyOf(updated)));
    }

    private static PersonResponse update(String sheetId, long id, PersonRequest p, PersonRepository repository,
            Audit audit, Rollup rollup) {
        Person person = repository.findForUpdate(sheetId, id).orElseThrow();
        Integer terms = p.terms().isEmpty() ? person.terms() : Integer.valueOf(p.terms());
        String contact = p.contact().isEmpty() ? person.contact() : p.contact();
        Person saved = new Person(person.id(), sheetId, person.name(), person.grade(), person.version() + 1,
                person.statementCount(), person.statedTotal(), person.statementDate(), person.retiredFrom(),
                person.holds(), person.grades(), terms, contact, person.retirements(), person.tags());
        repository.update(saved, person.version()); // the row is locked, so the version still holds
        if (!p.grade().equals(person.grade())) {
            repository.recordGrade(sheetId, id, p.grade(), repository.today(sheetId), p.user());
        }
        Person edited = repository.find(sheetId, id).orElse(saved);
        PersonResponse response = PersonResponse.from(edited, repository.clashing(sheetId).contains(id));
        RecordPersonEdited.write(p.user(), person, response, !java.util.Objects.equals(terms, person.terms()), audit, rollup);
        return response;
    }
}
