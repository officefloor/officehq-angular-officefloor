package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.HashSet;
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

/** Give each selected person on the sheet, in list order (by position), the grade from
 *  the from-date exactly as the person form would (see {@link ApplyPerson}), each as its own change:
 *  its PERSON_EDITED line, then the ROLLUP and TOTALS lines it moved. A selected id not on the sheet is
 *  skipped. On an archived sheet, or for a viewer, nobody is graded (0) and nothing is written. */
public class BulkGradePeople {

    public void grade(@Val BulkGradeRequest selected, @Val Sheet sheet, PersonRepository people,
            ClaimRepository claims, RateRepository rates, StatementRepository statements, Audit audit,
            net.officefloor.hq.app.setting.SheetRoleRepository roles,
            HttpServletRequest http, Out<BulkGradeResult> resultOut) throws InvalidPersonException {
        String user = Audit.user(http);
        if (sheet.isArchived() || net.officefloor.hq.app.setting.SheetRole.VIEWER.equals(roles.roleOf(sheet.getId(), user))) {
            resultOut.set(new BulkGradeResult(0));
            return;
        }
        Set<Long> ids = new HashSet<>(selected.personIds());
        LocalDate today = sheet.getToday();
        int graded = 0;
        PersonChecks.requireGrade(sheet, selected.grade());
        // a retired grade cannot be chosen: refused when it would be recorded for anyone selected
        if (sheet.isGradeRetired(selected.grade())) {
            for (Person person : people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId())) {
                if (ids.contains(person.getId())
                        && (selected.fromDate() != null || !selected.grade().equals(person.gradeOn(today)))) {
                    throw new InvalidPersonException(PersonChecks.retiredGrade(selected.grade()));
                }
            }
        }
        for (Person person : people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId())) {
            if (!ids.contains(person.getId())) {
                continue;
            }
            RollupSnapshot before = RollupSnapshot.of(sheet, people, claims, rates, statements);
            if (selected.fromDate() != null || !selected.grade().equals(person.gradeOn(today))) {
                person.recordGrade(selected.grade(), selected.fromDate() != null ? selected.fromDate() : today);
            }
            people.save(person);
            people.flush();
            audit.change("PERSON_EDITED", sheet.getId(), user,
                    "name=" + person.getName(), "grade=" + person.gradeOn(today));
            RollupLines.record(before, RollupSnapshot.of(sheet, people, claims, rates, statements), sheet, audit, user);
            graded++;
        }
        resultOut.set(new BulkGradeResult(graded));
    }
}
