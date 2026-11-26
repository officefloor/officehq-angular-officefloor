package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Imports people, in order. A line whose name matches a person of the sheet (by name or alias, ignoring case) updates
 * that person as the person form would: their grade is recorded from the sheet's today (nothing when it is already
 * the grade in force), and their terms and contact are set when the line gives them (kept when blank); their name is
 * kept. Every other line adds a person as the form would. One change: every line is checked against the sheet (an
 * added name not in the sheet's tree, a contact not in use by anyone else, no person matched twice) before anything
 * is stored, and the audit is written only once all of it is stored.
 */
public class BuildImportPeople {
    public void build(@PathVariable("sheetId") String sheetId, @Val ValidImport people,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<ImportPeopleResult> result) throws InvalidSheetIdException, InvalidPersonException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        List<Long> targets = new ArrayList<>();
        Set<Long> matched = new HashSet<>();
        int n = 0;
        for (PersonRequest person : people.people()) {
            n++;
            String where = "Line " + n + ": ";
            Long pid = repository.personIdByName(id, person.name());
            targets.add(pid);
            if (pid != null) {
                if (!matched.add(pid)) {
                    throw new InvalidPersonException(where + "The person " + repository.personName(id, pid)
                            + " is named more than once");
                }
                if (repository.personClashes(id, pid)) {
                    throw new InvalidPersonException(where + "The name or an alias of " + repository.personName(id, pid)
                            + " is already in use on a sheet of this sheet's tree");
                }
            } else if (repository.nameInTree(id, person.name(), null)) {
                throw new InvalidPersonException(where + "The name " + person.name()
                        + " is already in use on a sheet of this sheet's tree");
            }
            LocalDate gradeToday = repository.today(id);
            if (pid == null || !person.grade().equals(repository.grades(id).on(pid, gradeToday))) {
                repository.checkGradeNotRetired(id, person.grade(), where);
            }
            if (!person.contact().isEmpty() && repository.contactInUse(id, person.contact(), pid)) {
                throw new InvalidPersonException(where + "The contact " + person.contact()
                        + " is already in use on this sheet");
            }
        }
        LocalDate today = repository.today(id);
        List<Sheet> snapshots = new ArrayList<>();
        List<Runnable> records = new ArrayList<>();
        snapshots.add(repository.find(id));
        int added = 0;
        int updated = 0;
        for (int i = 0; i < people.people().size(); i++) {
            PersonRequest person = people.people().get(i);
            Long pid = targets.get(i);
            String contact = person.contact().isEmpty() ? null : person.contact();
            Integer terms = PersonTerms.of(person.terms());
            if (pid == null) {
                try {
                    repository.addPerson(id, person.name(), person.grade(), terms, contact);
                } catch (DuplicateKeyException e) {
                    throw new InvalidPersonException(
                            "The name " + person.name() + " or its contact is already in use on this sheet");
                }
                added++;
                records.add(() -> audit.personAdded(id, user, person.name(), person.grade(), terms, contact));
            } else {
                String name = repository.personName(id, pid);
                String contactBefore = repository.personContact(id, pid);
                Integer termsBefore = repository.personTerms(id, pid);
                String newContact = contact == null ? contactBefore : contact;
                Integer newTerms = person.terms().isBlank() ? termsBefore : terms;
                try {
                    repository.updatePerson(id, pid, name, newTerms, newContact, null);
                } catch (DuplicateKeyException e) {
                    throw new InvalidPersonException("The contact " + contact + " is already in use on this sheet");
                }
                if (!person.grade().equals(repository.grades(id).on(pid, today))) {
                    repository.setGrade(id, pid, person.grade(), today);
                }
                String grade = repository.grades(id).on(pid, today);
                updated++;
                records.add(() -> audit.personEdited(id, user, name, grade,
                        Objects.equals(termsBefore, newTerms) ? null : newTerms == null ? "" : newTerms.toString(),
                        Objects.equals(contactBefore, newContact) ? null : newContact == null ? "" : newContact));
            }
            snapshots.add(repository.find(id));
        }
        for (int i = 0; i < records.size(); i++) {
            records.get(i).run();
            audit.rollup(id, user, snapshots.get(i), snapshots.get(i + 1));
        }
        result.set(new ImportPeopleResult(snapshots.get(snapshots.size() - 1), added, updated));
    }
}
