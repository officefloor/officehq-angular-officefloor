package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PathVariable;
import net.officefloor.web.HttpHeaderParameter;

/**
 * Stores the validated name on an existing person of the sheet and records the grade from its from-date (blank: the
 * sheet's today) — nothing when the grade is the one in force on the sheet's today and the from-date is blank — and
 * records the terms from their from-date (replacing those recorded from that date), or with a blank from-date as the
 * terms from the beginning of time (nothing when they are those in force on the sheet's today) — and publishes the sheet; refused when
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
        LocalDate today = repository.today(id);
        // a retired grade may be kept (left as it was, with no from-date) but not chosen
        if (!(person.gradeFrom().isEmpty() && person.grade().equals(repository.grades(id).on(pid, today)))) {
            repository.checkGradeNotRetired(id, person.grade(), "");
        }
        String contactBefore = repository.personContact(id, pid);
        Integer baseBefore = repository.personTerms(id, pid);
        Integer inForceBefore = repository.personTermsOn(id, pid, today);
        Integer terms = PersonTerms.of(person.terms());
        boolean dated = !person.termsFrom().isEmpty();
        // undated: the terms from the beginning of time — left as they are when the terms entered are those in force
        // on the sheet's today (the editor shows those)
        Integer base = !dated && !java.util.Objects.equals(terms, inForceBefore) ? terms : baseBefore;
        // undated terms other than those in force on the sheet's today are a change of terms (recorded with the terms
        // then in force), even when the terms from the beginning of time were already those entered
        boolean termsChanged = !java.util.Objects.equals(base, baseBefore)
                || (!dated && !java.util.Objects.equals(terms, inForceBefore));
        boolean updated;
        try {
            updated = repository.updatePerson(id, pid, person.name(), base, contact, person.version());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(contact != null && repository.contactInUse(id, contact, pid)
                    ? "That contact is already in use on this sheet" : "That name is already in use on this sheet");
        }
        if (!updated) {
            throw new PersonConflictException("Someone else has saved this person meanwhile; the form now shows their values");
        }
        repository.setPersonTags(id, pid, BuildPerson.tagList(person.tags()));
        if (dated) {
            LocalDate from = LocalDate.parse(person.termsFrom());
            Integer[] was = repository.personTermsFrom(id, pid, from);
            if (was == null || !java.util.Objects.equals(was[0], terms)) {
                repository.setPersonTerms(id, pid, terms, from);
                termsChanged = true;
            }
        }
        String shown = repository.grades(id).on(pid, today);
        boolean blank = person.gradeFrom().isEmpty();
        if (!(blank && person.grade().equals(shown))) {
            repository.setGrade(id, pid, person.grade(), blank ? today : LocalDate.parse(person.gradeFrom()));
        }
        Sheet after = repository.find(id);
        audit.personEdited(id, user, person.name(), repository.grades(id).on(pid, today),
                termsChanged ? termsText(repository.personTermsOn(id, pid, today)) : null,
                java.util.Objects.equals(contactBefore, contact) ? null : contact == null ? "" : contact);
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }

    private static String termsText(Integer terms) {
        return terms == null ? "" : terms.toString();
    }
}
