package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.dao.DuplicateKeyException;

/**
 * Gives the loaded person the edited values and saves them. An edit made from a version someone
 * else has since changed is refused, as is a name or contact already in use.
 */
public class ApplyPerson {
    public void apply(@Val PersonRequest request, @Val Person person, PersonRepository repository,
            Out<PersonResponse> response, Out<TermsChanged> termsChanged) throws InvalidPersonException, PersonConflictException {
        if (request.version() == null || request.version() != person.version()) {
            throw new PersonConflictException(PersonResponse.from(person));
        }
        repository.lockTree(person.sheetId()); // names and aliases are checked one change after the other
        if (repository.takenInTree(person.sheetId(), request.name(), person.id())) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        // a person whose alias clashes elsewhere in the tree is refused every edit until it no longer does
        for (String alias : repository.aliases(person.sheetId(), person.id())) {
            if (repository.treeTaken(person.sheetId(), alias, null, null)) {
                throw new InvalidPersonException("The alias " + alias + " is already in use on another sheet of this sheet's tree.");
            }
        }
        // a contact not given (null, as from the bulk grade) keeps the stored one; blank clears it
        String contact = request.contact() == null ? person.contact()
                : request.contact().isEmpty() ? null : request.contact();
        if (repository.contactTaken(person.sheetId(), contact, person.id())) {
            throw new InvalidPersonException(PersonNames.CONTACT_TAKEN);
        }
        // Terms with a from-date are recorded from that date, keeping those already recorded. Terms with no
        // from-date are recorded (blank: cleared) from the beginning of time; left as the row showed them
        // (those in force on the sheet's today) they record nothing.
        Integer terms = request.terms().isEmpty() ? null : Integer.valueOf(request.terms());
        boolean termsDated = request.termsFrom() != null && !request.termsFrom().isEmpty();
        Integer undated = termsDated || java.util.Objects.equals(terms, person.termsNow()) ? person.terms() : terms;
        // The edit records terms when they differ from those it replaces: dated, from those in force on
        // their from-date; undated, from those the row showed.
        boolean recordsTerms = termsDated
                ? !java.util.Objects.equals(terms, Person.termsOn(person.terms(),
                        repository.datedTerms(person.sheetId(), person.id()), LocalDate.parse(request.termsFrom())))
                : !java.util.Objects.equals(terms, person.termsNow());
        Person renamed = new Person(person.id(), person.sheetId(), request.name(), person.grade(),
                person.version() + 1, person.statementCount(), person.statedTotal(), person.statementDate(),
                person.retiredFrom(), person.holds(), person.grades(),
                undated, contact, person.retirements(),
                request.tags() == null ? person.tags() : request.tags().isEmpty() ? null : request.tags());
        boolean saved;
        try {
            saved = repository.update(renamed, person.version());
        } catch (DuplicateKeyException e) {
            throw new InvalidPersonException(PersonNames.TAKEN);
        }
        if (!saved) {
            Person current = repository.find(person.sheetId(), person.id()).orElse(person);
            throw new PersonConflictException(PersonResponse.from(current));
        }
        // A save records the form's grade from its from-date (blank: the sheet's today), keeping the
        // grades already recorded; leaving the grade as the row showed it, with no from-date, records nothing.
        boolean dated = request.gradeFrom() != null && !request.gradeFrom().isEmpty();
        if (dated || !request.grade().equals(person.grade())) {
            LocalDate from = dated ? LocalDate.parse(request.gradeFrom()) : repository.today(person.sheetId());
            repository.recordGrade(person.sheetId(), person.id(), request.grade(), from, request.user());
        }
        if (termsDated) {
            repository.recordTerms(person.sheetId(), person.id(), terms, LocalDate.parse(request.termsFrom()), request.user());
        }
        termsChanged.set(new TermsChanged(recordsTerms));
        Person edited = repository.find(person.sheetId(), person.id()).orElse(renamed);
        response.set(PersonResponse.from(edited, repository.clashing(person.sheetId()).contains(person.id())));
    }
}
