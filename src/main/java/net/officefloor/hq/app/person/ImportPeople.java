package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Import people, line by line in order. A line whose name is a name or alias of a person on the sheet
 *  (compared as names are) updates that person as the person form edits one: their grade recorded from
 *  the sheet's today, their terms and contact set when the line gives them, writing PERSON_EDITED as the
 *  form does. Any other line adds a person as the form adds one (the name not on the sheet's tree, the
 *  contact not another person's). Every line is checked first; when any fails nothing is written. Each
 *  line is then its own change: its PERSON_ADDED or PERSON_EDITED line, then the ROLLUP and TOTALS lines
 *  it moved. */
public class ImportPeople {

    public void importPeople(@Val ImportedPeople imported, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, SheetTree tree,
            Audit audit, HttpServletRequest http, Out<ImportPeopleResult> resultOut) throws InvalidPersonException {
        List<Person> matched = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (ImportedPeople.Line line : imported.lines()) {
            PersonRequest request = line.person();
            Person person = people.findBySheetIdAndNameOrAlias(sheet.getId(), request.name()).orElse(null);
            String reason = null;
            String lineGrade = line.gradeBlank() ? sheet.defaultGradeOrA() : request.grade();
            boolean gradeChosen = person == null || !lineGrade.equals(person.gradeOn(sheet.getToday()));
            if (gradeChosen && !sheet.hasGrade(lineGrade)) {
                reason = PersonChecks.UNKNOWN_GRADE;
            } else if (gradeChosen && sheet.isGradeRetired(lineGrade)) {
                reason = PersonChecks.retiredGrade(lineGrade);
            } else if (person != null) {
                if (!seen.add(person.getId())) {
                    reason = person.getName() + " is already in this paste.";
                } else if (tree.takenInTree(sheet.getId(), person.getName()) || tree.aliasClashes(person)) {
                    reason = SheetTree.NAME_IN_TREE;
                } else if (ApplyPerson.contactTaken(people, sheet.getId(), request.contact(), person.getId())) {
                    reason = ApplyPerson.CONTACT_IN_USE;
                }
            } else if (tree.takenInTree(sheet.getId(), request.name())) {
                reason = SheetTree.NAME_IN_TREE;
            } else if (ApplyPerson.contactTaken(people, sheet.getId(), request.contact(), null)) {
                reason = ApplyPerson.CONTACT_IN_USE;
            }
            if (reason != null) {
                throw new InvalidPersonException("Line " + line.number() + ": " + reason);
            }
            matched.add(person);
        }
        String user = Audit.user(http);
        LocalDate today = sheet.getToday();
        int added = 0;
        int updated = 0;
        for (int i = 0; i < imported.lines().size(); i++) {
            ImportedPeople.Line importedLine = imported.lines().get(i);
            PersonRequest request = importedLine.person();
            String grade = importedLine.gradeBlank() ? sheet.defaultGradeOrA() : request.grade();
            Person existing = matched.get(i);
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            if (existing == null) {
                Person person = new Person(sheet.getId(), request.name(), grade);
                person.setTerms(request.termDays());
                person.setContact(request.contact());
                person.setPosition(people.nextPosition(sheet.getId()));
                people.save(person);
                people.flush();
                List<String> fields = new ArrayList<>(List.of("name=" + request.name(), "grade=" + grade));
                if (request.termDays() != null) {
                    fields.add("terms=" + request.termDays());
                }
                if (request.contact() != null) {
                    fields.add("contact=" + request.contact());
                }
                audit.change("PERSON_ADDED", sheet.getId(), user, fields.toArray(String[]::new));
                added++;
            } else {
                boolean termsChanged = request.termDays() != null
                        && !Objects.equals(existing.getTerms(), request.termDays());
                boolean contactChanged = request.contact() != null
                        && !Objects.equals(existing.getContact(), request.contact());
                if (termsChanged) {
                    existing.setTerms(request.termDays());
                }
                if (contactChanged) {
                    existing.setContact(request.contact());
                }
                if (!grade.equals(existing.gradeOn(today))) {
                    existing.recordGrade(grade, today);
                }
                people.save(existing);
                people.flush();
                List<String> fields = new ArrayList<>(List.of("name=" + existing.getName(),
                        "grade=" + existing.gradeOn(today)));
                if (termsChanged) {
                    fields.add("terms=" + request.termDays());
                }
                if (contactChanged) {
                    fields.add("contact=" + request.contact());
                }
                audit.change("PERSON_EDITED", sheet.getId(), user, fields.toArray(String[]::new));
                updated++;
            }
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
        }
        resultOut.set(new ImportPeopleResult(added, updated));
    }
}
