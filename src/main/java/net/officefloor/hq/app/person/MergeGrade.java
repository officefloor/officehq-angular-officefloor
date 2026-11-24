package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.RollupLines;
import net.officefloor.hq.app.rollup.RollupSnapshot;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.StatementRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Merge a grade into another (a steward only): GRADE_MERGED, then every person whose grade in force on
 *  the sheet's today is the merged grade, in list order (by position), is given the other grade from the
 *  sheet's today exactly as the person form would (see {@link ApplyPerson}), each as its own change: its
 *  PERSON_EDITED line, then the ROLLUP and TOTALS lines it moved; the merge then ends with the ROLLUP and
 *  TOTALS lines it moved as a whole, after every grade record of the merged grade those people hold,
 *  whatever its date, is made the other grade (retroactive: frozen and statement-bound figures stay).
 *  Refused, writing nothing, when the user
 *  is not a steward or the other grade is retired while anyone would be given it. */
public class MergeGrade {

    public void merge(@Val GradeMergeRequest merge, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, Audit audit,
            SheetRoleRepository roles, HttpServletRequest http, Out<GradeMergeResult> resultOut)
            throws InvalidPersonException {
        String user = Audit.user(http);
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), user))) {
            throw new InvalidPersonException("Only a steward can merge grades.");
        }
        PersonChecks.requireGrade(sheet, merge.from());
        PersonChecks.requireGrade(sheet, merge.into());
        LocalDate today = sheet.getToday();
        List<Person> merged = people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId()).stream()
                .filter(p -> merge.from().equals(p.gradeOn(today))).toList();
        if (!merged.isEmpty() && sheet.isGradeRetired(merge.into())) {
            throw new InvalidPersonException(PersonChecks.retiredGrade(merge.into()));
        }
        RollupSnapshot start = RollupSnapshot.of(sheet, people, claims, rates, statements);
        audit.change("GRADE_MERGED", sheet.getId(), user, "from=" + merge.from(), "into=" + merge.into());
        for (Person person : merged) {
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            person.recordGrade(merge.into(), today);
            people.save(person);
            people.flush();
            audit.change("PERSON_EDITED", sheet.getId(), user,
                    "name=" + person.getName(), "grade=" + person.gradeOn(today));
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
        }
        // the merge is retroactive: every grade record of the merged grade, whatever its date, becomes the other
        for (Person person : merged) {
            person.regradeAll(merge.from(), merge.into());
            people.save(person);
        }
        people.flush();
        // the merge as a whole is a change too: the ROLLUP and TOTALS lines it moved, after its people's own
        RollupLines.record(start, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
        resultOut.set(new GradeMergeResult(merged.size()));
    }
}
