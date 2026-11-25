package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * GET /api/sheets/{sheetId}/compare?with=X: per grade of this sheet, its summary due-total (people
 * not retired, on their grade on the sheet's today) beside the other sheet's (0.00 for a grade it has
 * no one on). No lines when the other sheet does not exist.
 */
public class CompareSheets {

    /** One line of the comparison. */
    public record Line(String grade, String mine, String theirs) {
    }

    private static final List<String> GRADES = List.of("A", "B", "C");

    public void compare(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "with", required = false) String with, Rollup rollup, PersonStore personStore,
            SheetStore sheetStore, net.officefloor.hq.app.settings.GradeStore grades, ObjectResponse<List<Line>> response) {
        String mine = sheetId == null ? "" : sheetId.trim();
        String other = with == null ? "" : with.trim();
        List<Line> lines = new ArrayList<>();
        if (!other.isEmpty() && sheetStore.today(other) != null && sheetStore.today(mine) != null) {
            Map<String, BigDecimal> a = gradeTotals(mine, rollup, personStore, sheetStore);
            Map<String, BigDecimal> b = gradeTotals(other, rollup, personStore, sheetStore);
            java.util.LinkedHashSet<String> codes = new java.util.LinkedHashSet<>(grades.codes(mine));
            codes.addAll(grades.codes(other));
            codes.addAll(a.keySet());
            codes.addAll(b.keySet());
            for (String g : codes) {
                lines.add(new Line(g, a.getOrDefault(g, BigDecimal.ZERO).setScale(2).toPlainString(),
                        b.getOrDefault(g, BigDecimal.ZERO).setScale(2).toPlainString()));
            }
        }
        response.send(lines);
    }

    /** Per grade, the due-totals of the sheet's people on it today (retired people left out). */
    static Map<String, BigDecimal> gradeTotals(String sheetId, Rollup rollup, PersonStore personStore,
            SheetStore sheetStore) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        for (String g : GRADES) out.put(g, BigDecimal.ZERO);
        Rollup.Snapshot snap = rollup.snapshot(sheetId);
        LocalDate today = sheetStore.today(sheetId);
        String day = today == null ? null : today.toString();
        for (Person p : personStore.list(sheetId)) {
            if (p.retiredFrom() != null) continue;
            String grade = p.grades() == null ? p.grade() : p.gradeOn(day);
            if (grade == null) continue;
            out.putIfAbsent(grade, BigDecimal.ZERO);
            Rollup.Figures f = snap.people().get(p.id());
            if (f == null || "n/a".equals(f.dueTotal())) continue;
            out.merge(grade, new BigDecimal(f.dueTotal()), BigDecimal::add);
        }
        return out;
    }
}
