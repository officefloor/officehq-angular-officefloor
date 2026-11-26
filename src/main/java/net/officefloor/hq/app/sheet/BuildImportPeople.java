package net.officefloor.hq.app.sheet;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Adds every imported person, in order, each as the person form would. One change: every line is checked against
 * the sheet (name, alias and contact not in use, name not in the sheet's tree) before anything is stored, and the
 * audit is written only once all of it is stored.
 */
public class BuildImportPeople {
    public void build(@PathVariable("sheetId") String sheetId, @Val ValidImport people,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<ImportPeopleResult> result) throws InvalidSheetIdException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        int n = 0;
        for (PersonRequest person : people.people()) {
            n++;
            String where = "Line " + n + ": ";
            if (repository.nameInUse(id, person.name(), null)) {
                throw new InvalidPersonException(where + "The name " + person.name() + " is already in use on this sheet");
            }
            if (repository.nameInTree(id, person.name(), null)) {
                throw new InvalidPersonException(where + "The name " + person.name()
                        + " is already in use on a sheet of this sheet's tree");
            }
            if (!person.contact().isEmpty() && repository.contactInUse(id, person.contact(), null)) {
                throw new InvalidPersonException(where + "The contact " + person.contact()
                        + " is already in use on this sheet");
            }
        }
        List<Sheet> snapshots = new ArrayList<>();
        snapshots.add(repository.find(id));
        for (PersonRequest person : people.people()) {
            String contact = person.contact().isEmpty() ? null : person.contact();
            try {
                repository.addPerson(id, person.name(), person.grade(), PersonTerms.of(person.terms()), contact);
            } catch (DuplicateKeyException e) {
                throw new InvalidPersonException("The name " + person.name() + " or its contact is already in use on this sheet");
            }
            snapshots.add(repository.find(id));
        }
        for (int i = 0; i < people.people().size(); i++) {
            PersonRequest person = people.people().get(i);
            audit.personAdded(id, user, person.name(), person.grade(), PersonTerms.of(person.terms()),
                    person.contact().isEmpty() ? null : person.contact());
            audit.rollup(id, user, snapshots.get(i), snapshots.get(i + 1));
        }
        result.set(new ImportPeopleResult(snapshots.get(snapshots.size() - 1), people.people().size()));
    }
}
