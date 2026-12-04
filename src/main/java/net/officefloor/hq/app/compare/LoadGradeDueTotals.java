package net.officefloor.hq.app.compare;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * GET /api/sheets/{sheetId}/grade-due-totals: the sheet's summary due-total per grade, used to compare
 * another sheet with it. A sheet never loaded is not created: it is reported as not existing.
 */
public class LoadGradeDueTotals {
    public void load(@PathVariable("sheetId") String sheetId, SheetStore sheets, Rollup rollup,
            PersonStore personStore, ObjectResponse<GradeDueTotals> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        if (!sheets.exists(sheet)) {
            response.send(new GradeDueTotals(false, Map.of()));
            return;
        }
        Map<String, BigDecimal> byGrade = new LinkedHashMap<>();
        for (String g : SettingsStore.GRADES) {
            byGrade.put(g, BigDecimal.ZERO.setScale(2));
        }
        Rollup.Snapshot s = rollup.snapshot(sheet);
        for (Person p : personStore.list(sheet)) {
            Rollup.Figures f = s.people().get(p.id());
            if (p.retiredFrom() != null || f == null || "n/a".equals(f.dueTotal())) {
                continue;
            }
            byGrade.merge(p.grade(), new BigDecimal(f.dueTotal()), BigDecimal::add);
        }
        Map<String, String> out = new LinkedHashMap<>();
        byGrade.forEach((g, v) -> out.put(g, v.setScale(2).toPlainString()));
        response.send(new GradeDueTotals(true, out));
    }
}
