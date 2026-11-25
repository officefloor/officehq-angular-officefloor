package net.officefloor.hq.app.rate;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/rates/inherited: the rates of the sheet's parent, its parent's parent and
 *  so on (nearest first, at most three levels up), then for a cloned sheet those of the sheet it was
 *  cloned from (and so on up that sheet's parents and source), each by grade then from-date; empty with none.
 *  With an as-of date each ancestor's rates are those it had as of that date; an ancestor with nothing
 *  recorded by then (its own today runs on its own clock, later than the date) shows its rates as they are.
 *  As of a date before the sheet's own first change the sheet stood empty and inherits nothing. */
public class ListInheritedRates {
    public void list(@PathVariable("sheetId") String sheetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "asOf", required = false) String asOf,
            net.officefloor.hq.app.statement.SheetHistory history, RateStore store,
            ObjectResponse<List<List<Rate>>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf);
        if (on == null) {
            response.send(store.ancestors(sheet));
            return;
        }
        // before the sheet's first change it stood empty: nothing to inherit from
        if (history.asOf(sheet, on) == null) {
            response.send(List.of());
            return;
        }
        response.send(store.ancestorIds(sheet).stream().map(id -> {
            net.officefloor.hq.app.statement.SheetHistory.State then = history.asOf(id, on);
            return then == null ? store.list(id) : history.view(id, on).rates();
        }).toList());
    }
}
