package net.officefloor.hq.app.person;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Gives each selected person, in list order (by position), the grade from the from-date exactly as
 * saving the person form with it would: the grade is recorded from its from-date (blank: the sheet's today) —
 * except that the grade in force on the sheet's today with a blank from-date records nothing — the person's
 * version moves on, and PERSON_EDITED then what it moved (ROLLUP, TOTALS) are audited. Ids not of a person on the
 * sheet are passed over; choosing a retired grade for anyone is refused, changing no one. A viewer, or an archived sheet, changes no one: 0, nothing written, as the other bulk actions.
 */
public class GradeSelectedPeople {
    public BulkGradeResponse grade(@Val BulkGradeRequest body, @PathVariable("sheetId") String sheetId,
            PersonRepository people, SheetRepository sheets, Rollup rollup, Audit audit, HttpServletRequest request,
            net.officefloor.hq.app.setting.SettingsRepository settings,
            net.officefloor.hq.app.grade.GradeRepository grades) throws InvalidPersonException {
        String sheet = sheetId.trim();
        String user = AuditLine.user(request);
        if (settings.isViewer(sheet, user) || sheets.isArchived(sheet)) {
            return new BulkGradeResponse(0);
        }
        Set<Long> selected = new HashSet<>();
        for (String raw : body.ids()) {
            try {
                selected.add(Long.parseLong(raw == null ? "" : raw.trim()));
            } catch (NumberFormatException e) {
                // not an id: passed over
            }
        }
        LocalDate today = sheets.today(sheet);
        boolean blankFrom = body.from().isEmpty();
        LocalDate from = blankFrom ? today : LocalDate.parse(body.from());
        for (Person p : people.list(sheet)) {
            if (selected.contains(p.id()) && !(blankFrom && body.grade().equals(p.gradeOn(today)))) {
                net.officefloor.hq.app.grade.RetiredGradeCheck.check(grades, sheet, body.grade());
            }
        }
        int graded = 0;
        for (Person p : people.list(sheet)) {
            if (!selected.contains(p.id())) continue;
            Figures before = rollup.figures(sheet);
            if (!people.update(p.id(), p.version(), p.name())) continue;
            if (!(blankFrom && body.grade().equals(p.gradeOn(today)))) {
                people.setGrade(p.id(), body.grade(), from);
            }
            Person now = people.find(sheet, p.id());
            audit.record(AuditLine.of("PERSON_EDITED", sheet, user, "name=" + now.name(), "grade=" + now.grade()));
            rollup.record(sheet, user, before);
            graded++;
        }
        return new BulkGradeResponse(graded);
    }
}
