package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.person.GradeFrom;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * A sheet's summary due-total per grade (GET /api/sheets/{sheetId}/grade-due-totals), as the summary shows it: the
 * people not retired, by their grade on the sheet's today, their due-totals added up (n/a skipped). A grade no one is
 * on is left out. Never creates the sheet: one that does not exist answers {@code exists=false}.
 */
public class LoadGradeDueTotals {
    public void load(@PathVariable("sheetId") String sheetId, SheetRepository sheets, PersonRepository people,
            Rollup rollup,
            @org.springframework.web.bind.annotation.RequestParam(name = net.officefloor.hq.app.asof.AsOfView.PREVIEW, required = false) String preview,
            net.officefloor.hq.app.asof.AsOfView view, Out<GradeDueTotalsResponse> out) {
        String id = sheetId.trim();
        if (sheets.today(id).isEmpty()) {
            out.set(new GradeDueTotalsResponse(false, Map.of()));
            return;
        }
        out.set(view.read(id, (String) null, preview, () -> totals(id, sheets, people, rollup)));
    }

    private static GradeDueTotalsResponse totals(String id, SheetRepository sheets, PersonRepository people,
            Rollup rollup) {
        String today = sheets.today(id).map(Object::toString).orElse(null);
        Map<Long, Rollup.Figures> figures = rollup.take(id).people();
        Map<String, BigDecimal> sums = new LinkedHashMap<>();
        for (PersonResponse p : people.list(id)) {
            if (p.retiredFrom() != null) {
                continue;
            }
            String grade = p.grades() == null ? null : GradeFrom.on(p.grades(), today);
            if (grade == null) {
                grade = p.grade();
            }
            Rollup.Figures f = figures.get(p.id());
            BigDecimal due = f == null || "n/a".equals(f.dueTotal()) ? BigDecimal.ZERO : new BigDecimal(f.dueTotal());
            sums.merge(grade, due, BigDecimal::add);
        }
        Map<String, String> totals = new LinkedHashMap<>();
        sums.forEach((g, v) -> totals.put(g, v.setScale(2).toPlainString()));
        return new GradeDueTotalsResponse(true, totals);
    }
}
