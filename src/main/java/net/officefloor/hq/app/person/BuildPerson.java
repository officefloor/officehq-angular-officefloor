package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds the person to the sheet, their terms from their from-date when one is given (else from the beginning of
 * time), refusing a retired grade; the stored person goes to the next step.
 */
public class BuildPerson {
    public Person build(@Val PersonRequest request, @Val Sheet sheet, PersonRepository repository,
            net.officefloor.hq.app.grade.GradeRepository grades) throws InvalidPersonException {
        net.officefloor.hq.app.grade.RetiredGradeCheck.check(grades, sheet.id(), request.grade());
        java.time.LocalDate termsFrom = request.termsFromDate();
        Person person = repository.insert(sheet.id(), request.name(), request.grade(),
                termsFrom == null ? request.termsDays() : null, request.contactValue());
        String tags = request.tagsValue();
        if (tags == null && termsFrom == null) return person;
        if (termsFrom != null) repository.setTerms(person.id(), request.termsDays(), termsFrom);
        if (tags != null) repository.setTags(sheet.id(), person.id(), tags);
        return repository.find(sheet.id(), person.id());
    }
}
