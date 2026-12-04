package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/people/import: for every imported line, in order, update the person on
 * the sheet it names (by name or alias) exactly as the person form would — their grade from the
 * sheet's today, their terms and contact when the line gives them — or else add them as the person
 * form would (audited and rolled up the same). Every line is checked against the sheet first: when
 * any is refused, nothing is written.
 */
public class ImportPeople {
    public void importPeople(@PathVariable("sheetId") String sheetId, @Val ImportLines lines, PersonStore store,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<ImportResult> response) throws InvalidSheetRequestException, PersonConflictException {
        String sheet = SheetIds.check(sheetId);
        String by = SignedInUser.name(user);
        List<PersonFields> people = lines.people();
        List<Person> matched = new ArrayList<>();
        for (int i = 0; i < people.size(); i++) {
            PersonFields line = people.get(i);
            try {
                Person existing = store.findByName(sheet, line.name());
                if (existing == null) {
                    store.checkAddable(sheet, line);
                } else {
                    for (Person other : matched) {
                        if (other != null && other.id() == existing.id()) {
                            throw new InvalidSheetRequestException("that person is already earlier in the import.");
                        }
                    }
                    store.checkUpdatable(sheet, existing.id(), editOf(existing, line));
                }
                matched.add(existing);
            } catch (InvalidSheetRequestException e) {
                throw new InvalidSheetRequestException("Person " + (i + 1) + " (" + line.name() + "): "
                        + e.getMessage());
            }
        }
        List<Person> done = new ArrayList<>();
        int added = 0;
        int updated = 0;
        for (int i = 0; i < people.size(); i++) {
            PersonFields line = people.get(i);
            Person existing = matched.get(i);
            Rollup.Snapshot before = rollup.snapshot(sheet);
            Person p;
            if (existing == null) {
                p = store.add(sheet, line);
                audit.record("PERSON_ADDED sheet=" + sheet + " by=" + by + " name=" + p.name() + " grade=" + p.grade()
                        + (p.terms() == null ? "" : " terms=" + p.terms())
                        + (p.contact() == null ? "" : " contact=" + p.contact()));
                added++;
            } else {
                Person was = store.find(sheet, existing.id());
                PersonFields fields = editOf(was, line);
                p = store.update(sheet, existing.id(), fields);
                audit.record(UpdatePerson.edited(sheet, by, was, p, fields));
                updated++;
            }
            rollup.report(sheet, by, before);
            done.add(p);
        }
        response.send(new ImportResult(added, updated, done));
    }

    /** The edit a line makes to a person: their name kept, the line's grade, its terms and contact when given. */
    private static PersonFields editOf(Person person, PersonFields line) {
        return new PersonFields(person.name(), line.grade(), null, null,
                line.terms() != null ? line.terms() : person.terms(),
                line.contact() != null ? line.contact() : person.contact(), person.tags());
    }
}
