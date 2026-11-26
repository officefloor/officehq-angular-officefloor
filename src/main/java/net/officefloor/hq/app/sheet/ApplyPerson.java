package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/**
 * Stores the validated name on an existing person of the sheet and records the grade from its from-date (blank: the
 * sheet's today) — nothing when the grade is the one in force on the sheet's today and the from-date is blank — and publishes the sheet; refused when
 * someone else saved the person after the editor loaded it (its version has moved on).
 */
public class ApplyPerson {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val PersonRequest person, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository, Out<Sheet> sheet)
            throws InvalidSheetIdException, PersonNotFoundException, InvalidPersonException, PersonConflictException {
        String id = SheetIds.valid(sheetId);
        Sheet before = repository.find(id);
        long pid;
        try {
            pid = Long.parseLong(personId);
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        if (!repository.personExists(id, pid)) {
            throw new PersonNotFoundException("No such person on this sheet");
        }
        if (repository.nameInUse(id, person.name(), pid)) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        // a person clashing with the tree may be edited only by a rename that leaves no name or alias clashing
        if (SheetRepository.clashes(repository.treeNameKeys(id, null), person.name(), repository.personAliases(id, pid))) {
            throw new InvalidPersonException("That name or alias is already in use on a sheet of this sheet's tree");
        }
        String contact = person.contact().isEmpty() ? null : person.contact();
        if (contact != null && repository.contactInUse(id, contact, pid)) {
            throw new InvalidPersonException("That contact is already in use on this sheet");
        }
        String contactBefore = repository.personContact(id, pid);
        Integer termsBefore = repository.personTerms(id, pid);
        Integer terms = PersonTerms.of(person.terms());
        boolean updated;
        try {
            updated = repository.updatePerson(id, pid, person.name(), terms, contact, person.version());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(contact != null && repository.contactInUse(id, contact, pid)
                    ? "That contact is already in use on this sheet" : "That name is already in use on this sheet");
        }
        if (!updated) {
            throw new PersonConflictException("Someone else has saved this person meanwhile; the form now shows their values");
        }
        repository.setPersonTags(id, pid, BuildPerson.tagList(person.tags()));
        LocalDate today = repository.today(id);
        String shown = repository.grades(id).on(pid, today);
        boolean blank = person.gradeFrom().isEmpty();
        if (!(blank && person.grade().equals(shown))) {
            repository.setGrade(id, pid, person.grade(), blank ? today : LocalDate.parse(person.gradeFrom()));
        }
        Sheet after = repository.find(id);
        audit.personEdited(id, user, person.name(), repository.grades(id).on(pid, today),
                java.util.Objects.equals(termsBefore, terms) ? null : terms == null ? "" : terms.toString(),
                java.util.Objects.equals(contactBefore, contact) ? null : contact == null ? "" : contact);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
