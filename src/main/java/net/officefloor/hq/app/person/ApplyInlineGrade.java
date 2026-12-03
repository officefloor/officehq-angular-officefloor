package net.officefloor.hq.app.person;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Saves a row's grade exactly as the person form would with the grade from the sheet's today: the person's
 * other fields kept, the version raised (so an editor open on the old version is refused), PERSON_EDITED
 * and the rollup lines for the figures that moved.
 */
public class ApplyInlineGrade {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @Val InlineGradeRequest request, PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades, SheetRepository sheets, Audit audit,
            Rollup rollup, Out<PersonResponse> person) throws PersonNotFoundException, InvalidPersonException {
        String id = sheetId.trim();
        long pid;
        try {
            pid = Long.parseLong(personId.trim());
        } catch (NumberFormatException e) {
            throw new PersonNotFoundException(id, personId);
        }
        if (!people.lock(id, pid)) {
            throw new PersonNotFoundException(id, personId);
        }
        PersonResponse stored = people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId));
        sheets.today(id).orElseThrow(() -> new PersonNotFoundException(id, personId));
        // no from-date: a changed grade is recorded from the sheet's today, an unchanged one records nothing
        PersonRequest edit = new PersonRequest(request.user(), stored.name(), request.grade(), stored.version(),
                null, stored.terms() == null ? null : String.valueOf(stored.terms()), stored.contact(), stored.tags());
        if (ApplyPerson.choosesRetired(grades, id, stored, edit)) {
            throw new InvalidPersonException(net.officefloor.hq.app.grade.GradeRepository.refusal(request.grade()));
        }
        ApplyPerson.edit(id, pid, stored, edit, people, sheets, audit, rollup);
        person.set(people.find(id, pid).orElseThrow(() -> new PersonNotFoundException(id, personId)));
    }
}
