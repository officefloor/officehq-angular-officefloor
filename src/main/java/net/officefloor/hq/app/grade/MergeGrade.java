package net.officefloor.hq.app.grade;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Merges a grade into another (steward only): audits GRADE_MERGED, then gives every person whose grade in force on
 * the sheet's today is the merged grade the other one from the sheet's today, in list order, exactly as saving the
 * person form with it would — the person's version moves on, and PERSON_EDITED then what it moved (ROLLUP, TOTALS)
 * are audited; then, retroactively, every grade record of each moved person on the merged grade
 * becomes the other grade, whatever its from-date (so all their claims use the other grade's rates, terms and
 * thresholds; frozen and statement-bound figures are unchanged); then what the merge as a whole moved (ROLLUP, TOTALS) is audited. Refused, changing nothing, for anyone but a steward, or when the other grade is retired and someone
 * would be given it.
 */
public class MergeGrade {
    public GradeMergeResponse merge(@Val ValidGradeMerge merge, @Val Sheet sheet, PersonRepository people,
            SheetRepository sheets, SettingsRepository settings, GradeRepository grades, Rollup rollup, Audit audit,
            HttpServletRequest request) throws InvalidGradeException {
        String sheetId = sheet.id();
        String user = AuditLine.user(request);
        if (!"steward".equals(settings.role(sheetId, user))) {
            throw new InvalidGradeException("Only a steward can merge grades.");
        }
        LocalDate today = sheets.today(sheetId);
        List<Person> affected = people.list(sheetId).stream()
                .filter(p -> merge.from().equals(p.gradeOn(today))).toList();
        if (!affected.isEmpty() && grades.isRetired(sheetId, merge.into())) {
            throw new InvalidGradeException("The grade " + merge.into() + " is retired and cannot be chosen.");
        }
        audit.record(AuditLine.of("GRADE_MERGED", sheetId, user, "from=" + merge.from(), "into=" + merge.into()));
        Figures mergeBefore = rollup.figures(sheetId);
        int merged = 0;
        List<Person> moved = new java.util.ArrayList<>();
        for (Person p : affected) {
            Figures before = rollup.figures(sheetId);
            if (!people.update(p.id(), p.version(), p.name())) continue;
            people.setGrade(p.id(), merge.into(), today);
            Person now = people.find(sheetId, p.id());
            audit.record(AuditLine.of("PERSON_EDITED", sheetId, user, "name=" + now.name(), "grade=" + now.grade()));
            rollup.record(sheetId, user, before);
            moved.add(p);
            merged++;
        }
        // retroactive: every grade record of a moved person on the merged grade becomes the other grade
        for (Person p : moved) {
            people.regrade(p.id(), merge.from(), merge.into());
        }
        // then what the merge as a whole moved
        rollup.record(sheetId, user, mergeBefore);
        return new GradeMergeResponse(merged);
    }
}
