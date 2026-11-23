package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add a person per imported line, in order. Every line is first checked as the person form checks an
 *  add (the name not a name or alias on the sheet nor on its tree, the contact not another person's);
 *  when any line fails nothing is written. Each person is then added as its own change, exactly as the
 *  form adds one: its PERSON_ADDED line, then the ROLLUP and TOTALS lines it moved. */
public class ImportPeople {

    public void importPeople(@Val ImportedPeople imported, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, SheetTree tree,
            Audit audit, HttpServletRequest http, Out<ImportPeopleResult> resultOut) throws InvalidPersonException {
        for (ImportedPeople.Line line : imported.lines()) {
            PersonRequest request = line.person();
            String reason = null;
            if (people.nameOrAliasTaken(sheet.getId(), request.name())) {
                reason = ApplyPerson.NAME_IN_USE;
            } else if (tree.takenInTree(sheet.getId(), request.name())) {
                reason = SheetTree.NAME_IN_TREE;
            } else if (ApplyPerson.contactTaken(people, sheet.getId(), request.contact(), null)) {
                reason = ApplyPerson.CONTACT_IN_USE;
            }
            if (reason != null) {
                throw new InvalidPersonException("Line " + line.number() + ": " + reason);
            }
        }
        String user = Audit.user(http);
        for (ImportedPeople.Line line : imported.lines()) {
            PersonRequest request = line.person();
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            Person person = new Person(sheet.getId(), request.name(), request.grade());
            person.setTerms(request.termDays());
            person.setContact(request.contact());
            people.save(person);
            people.flush();
            List<String> fields = new ArrayList<>(List.of("name=" + request.name(), "grade=" + request.grade()));
            if (request.termDays() != null) {
                fields.add("terms=" + request.termDays());
            }
            if (request.contact() != null) {
                fields.add("contact=" + request.contact());
            }
            audit.change("PERSON_ADDED", sheet.getId(), user, fields.toArray(String[]::new));
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
        }
        resultOut.set(new ImportPeopleResult(imported.lines().size()));
    }
}
