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
        Integer termsBefore = repository.personTerms(id, pid);
        Integer terms = PersonTerms.of(person.terms());
        boolean updated;
        try {
            updated = repository.updatePerson(id, pid, person.name(), terms, person.version());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException("That name is already in use on this sheet");
        }
        if (!updated) {
            throw new PersonConflictException("Someone else has saved this person meanwhile; the form now shows their values");
        }
        LocalDate today = repository.today(id);
        String shown = repository.grades(id).on(pid, today);
        boolean blank = person.gradeFrom().isEmpty();
        if (!(blank && person.grade().equals(shown))) {
            repository.setGrade(id, pid, person.grade(), blank ? today : LocalDate.parse(person.gradeFrom()));
        }
        Sheet after = repository.find(id);
        audit.personEdited(id, user, person.name(), repository.grades(id).on(pid, today),
                java.util.Objects.equals(termsBefore, terms) ? null : terms == null ? "" : terms.toString());
        audit.rollup(id, user, before, after);
        sheet.set(after);
    }
}
