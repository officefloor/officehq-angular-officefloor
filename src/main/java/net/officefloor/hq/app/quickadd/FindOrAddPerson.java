package net.officefloor.hq.app.quickadd;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** The person the quick-add names (by name or alias, matched as the person form matches names: trimmed,
 *  ignoring case); when none is on the sheet, add them as the person form would, audited the same way. The
 *  addition is part of the quick-add's transaction, so a refused claim takes it back. */
public class FindOrAddPerson {

    public void find(@Val PersonRequest request, @Val Sheet sheet, PersonRepository people, ClaimRepository claims,
            RateRepository rates, StatementRepository statements, Audit audit, HttpServletRequest http,
            net.officefloor.hq.app.person.SheetTree tree, Out<Person> personOut)
            throws net.officefloor.hq.app.person.InvalidPersonException {
        Person found = people.findBySheetIdAndNameOrAlias(sheet.getId(), request.name()).orElse(null);
        if (found == null && tree.takenInTree(sheet.getId(), request.name())) {
            throw new net.officefloor.hq.app.person.InvalidPersonException(
                    "That name is already in use on a sheet of this sheet's tree.");
        }
        if (found == null) {
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            String grade = sheet.defaultGradeOrA();
            if (sheet.isGradeRetired(grade)) {
                throw new net.officefloor.hq.app.person.InvalidPersonException(
                        net.officefloor.hq.app.person.PersonChecks.retiredGrade(grade));
            }
            Person added = new Person(sheet.getId(), request.name(), grade);
            added.setPosition(people.nextPosition(sheet.getId()));
            found = people.save(added);
            people.flush(); // a refused write fails here, before anything is audited
            String user = Audit.user(http);
            audit.change("PERSON_ADDED", sheet.getId(), user, "name=" + request.name(), "grade=" + grade);
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit,
                    user);
        }
        personOut.set(found);
    }
}
