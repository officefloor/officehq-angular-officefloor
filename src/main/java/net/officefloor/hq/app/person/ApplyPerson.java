package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Stores the person's new name, and records the form's grade from its from-date (blank: the sheet's
 * today), keeping the grades already recorded — except that a grade left as the row showed it (the one
 * in force on the sheet's today) with a blank from-date records nothing. Likewise records the form's terms from
 * their from-date, keeping (or, for the same from-date, replacing) the ones already recorded; with a blank from-date
 * terms other than those in force on the sheet's today are recorded (blank: cleared) from the beginning of time. Refuses a name another person
 * on the sheet, or anyone on a sheet of its tree, already uses (and any edit while one of their aliases clashes there), and refuses the edit when the person has been saved since the version the
 * form loaded, and refuses choosing a retired grade; the person as it now is goes to the next step.
 */
public class ApplyPerson {
    /** Request attribute set when the edit recorded terms (whether or not they differ from those stored). */
    static final String TERMS_RECORDED = ApplyPerson.class.getName() + ".termsRecorded";

    public Person apply(@Val PersonRequest request, @Val Person person, PersonRepository repository,
            SheetRepository sheets, jakarta.servlet.http.HttpServletRequest http,
            net.officefloor.hq.app.grade.GradeRepository grades) throws InvalidPersonException, PersonConflictException {
        long expected = request.version() == null ? person.version() : request.version();
        if (expected != person.version()) {
            throw conflict();
        }
        DuplicatePersonNameCheck.check(repository, person.sheetId(), request.name(), person.id());
        DuplicatePersonNameCheck.checkTree(repository, sheets, person.sheetId(), request.name(), person.id());
        for (String alias : person.aliases()) {
            if (repository.nameInSheets(sheets.tree(person.sheetId()), alias, person.id())) {
                throw new InvalidPersonException("The alias \"" + alias + "\" is already in use in this sheet's tree.");
            }
        }
        boolean contactGiven = request.contact() != null;
        if (contactGiven) {
            DuplicatePersonNameCheck.checkContact(repository, person.sheetId(), request.contactValue(), person.id());
        }
        LocalDate today = sheets.today(person.sheetId());
        boolean blankFrom = request.gradeFrom() == null || request.gradeFrom().isEmpty();
        if (!(blankFrom && request.grade().equals(person.gradeOn(today)))) {
            // choosing a grade: a retired one is refused (keeping the one in force, with no from-date, is not a choice)
            net.officefloor.hq.app.grade.RetiredGradeCheck.check(grades, person.sheetId(), request.grade());
        }
        if (!repository.update(person.id(), expected, request.name())) {
            throw conflict();
        }
        if (!(blankFrom && request.grade().equals(person.gradeOn(today)))) {
            repository.setGrade(person.id(), request.grade(), blankFrom ? today : LocalDate.parse(request.gradeFrom()));
        }
        LocalDate termsFrom = request.termsFromDate();
        if (termsFrom != null) {
            repository.setTerms(person.id(), request.termsDays(), termsFrom);
            http.setAttribute(TERMS_RECORDED, Boolean.TRUE);
        } else if (!java.util.Objects.equals(request.termsDays(), person.terms())) {
            repository.setTerms(person.id(), request.termsDays());
            http.setAttribute(TERMS_RECORDED, Boolean.TRUE);
        }
        if (contactGiven && !java.util.Objects.equals(request.contactValue(), person.contact())) {
            repository.setContact(person.id(), request.contactValue());
        }
        if (request.tags() != null && !java.util.Objects.equals(request.tagsValue(), person.tags())) {
            repository.setTags(person.sheetId(), person.id(), request.tagsValue());
        }
        return repository.find(person.sheetId(), person.id());
    }

    private static PersonConflictException conflict() {
        return new PersonConflictException(
                "Someone else has saved this person since you opened it; the form now shows the current values.");
    }
}
