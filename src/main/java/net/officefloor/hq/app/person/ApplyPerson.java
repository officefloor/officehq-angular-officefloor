package net.officefloor.hq.app.person;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Change a person (refusing an edit of a version saved over since its form loaded it)'s name and grade, refusing a name another person on the sheet already has. */
public class ApplyPerson {

    static final String STALE = "Someone else saved this person since you opened it: the form now shows the current values.";

    static final String NAME_IN_USE = "That name is already in use on this sheet.";

    static final String CONTACT_IN_USE = "That contact is already another person's on this sheet.";

    /** Whether {@code contact} (null: none) is already the contact of a person on the sheet other than {@code self}. */
    static boolean contactTaken(PersonRepository repository, String sheetId, String contact, Long self) {
        return contact != null && repository.findBySheetIdAndContact(sheetId, contact).stream()
                .anyMatch(other -> !other.getId().equals(self));
    }

    public void apply(@Val PersonRequest request, @Val Person person, @Val Sheet sheet, PersonRepository repository, SheetTree tree,
            net.officefloor.plugin.variable.Out<TermsChange> termsChange,
            net.officefloor.plugin.variable.Out<ContactChange> contactChange)
            throws InvalidPersonException, PersonConflictException {
        if (request.version() == null || request.version() != person.getVersion()) {
            throw new PersonConflictException(STALE);
        }
        boolean taken = repository.findBySheetIdAndNameKey(person.getSheetId(), Person.nameKey(request.name()))
                .filter(other -> !other.getId().equals(person.getId()))
                .isPresent()
                || !repository.findBySheetIdAndAliasKey(person.getSheetId(), Person.nameKey(request.name())).isEmpty();
        if (taken) {
            throw new InvalidPersonException(NAME_IN_USE);
        }
        // a person clashing with the tree may be edited only to a name that does not (and with no clashing alias)
        if (tree.takenInTree(person.getSheetId(), request.name()) || tree.aliasClashes(person)) {
            throw new InvalidPersonException(SheetTree.NAME_IN_TREE);
        }
        if (contactTaken(repository, person.getSheetId(), request.contact(), person.getId())) {
            throw new InvalidPersonException(CONTACT_IN_USE);
        }
        contactChange.set(new ContactChange(!java.util.Objects.equals(person.getContact(), request.contact()),
                request.contact()));
        person.setContact(request.contact());
        person.setTags(request.tags());
        sheet.useTags(request.tags());
        // terms differing from those the row showed are recorded (for the audit, see AuditPersonEdited)
        termsChange.set(new TermsChange(!java.util.Objects.equals(person.getTerms(), request.termDays()),
                request.termDays()));
        person.setTerms(request.termDays());
        person.setName(request.name());
        // the form's grade from its from-date (blank: the sheet's today), keeping the grades already
        // recorded; leaving the grade as the row showed it with the from-date blank records nothing
        LocalDate today = sheet.getToday();
        if (request.from() != null || !request.grade().equals(person.gradeOn(today))) {
            person.recordGrade(request.grade(), request.from() != null ? request.from() : today);
        }
        repository.save(person);
    }
}
