package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Records the row's grade from the sheet's today exactly as saving the person form with it (and a blank
 * from-date) would: the grade already in force on the sheet's today records nothing, but the person's version
 * still moves on. The person as it now is goes to the next step.
 */
public class ApplyInlineGrade {
    public Person apply(@Val InlineGradeRequest request, @Val Person person, PersonRepository repository,
            SheetRepository sheets, net.officefloor.hq.app.grade.GradeRepository grades)
            throws InvalidPersonException, PersonConflictException {
        if (!request.grade().equals(person.gradeOn(sheets.today(person.sheetId())))) {
            net.officefloor.hq.app.grade.RetiredGradeCheck.check(grades, person.sheetId(), request.grade());
        }
        // the same name checks the person form makes on a save
        DuplicatePersonNameCheck.check(repository, person.sheetId(), person.name(), person.id());
        DuplicatePersonNameCheck.checkTree(repository, sheets, person.sheetId(), person.name(), person.id());
        for (String alias : person.aliases()) {
            if (repository.nameInSheets(sheets.tree(person.sheetId()), alias, person.id())) {
                throw new InvalidPersonException("The alias \"" + alias + "\" is already in use in this sheet's tree.");
            }
        }
        if (!repository.update(person.id(), person.version(), person.name())) {
            throw new PersonConflictException("Someone else has saved this person meanwhile; try again.");
        }
        LocalDate today = sheets.today(person.sheetId());
        if (!request.grade().equals(person.gradeOn(today))) {
            repository.setGrade(person.id(), request.grade(), today);
        }
        return repository.find(person.sheetId(), person.id());
    }
}
