package net.officefloor.hq.app.rollup;

import java.util.Map;
import java.util.TreeMap;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Whether a sheet exists and its per-grade due-totals (retired people left out), two decimals; nothing when absent. */
public class ListGradeDueTotals {

    /** {@code exists} false for a sheet never loaded, with no grades. */
    public record GradeDueTotalsResponse(boolean exists, Map<String, String> gradeDueTotals) {
    }

    public void list(@PathVariable("sheetId") String sheetId, SheetRepository sheets, Rollup rollup,
            ObjectResponse<GradeDueTotalsResponse> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            response.send(new GradeDueTotalsResponse(false, Map.of()));
            return;
        }
        Map<String, String> out = new TreeMap<>();
        rollup.breakdown(id).gradeDue().forEach((g, d) -> out.put(g, d.setScale(2).toPlainString()));
        response.send(new GradeDueTotalsResponse(true, out));
    }
}
