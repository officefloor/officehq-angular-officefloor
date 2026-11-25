package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.statement.SheetHistory;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/sheets/{sheetId}/pools: the sheet's pools, in the order added, with members and totals.
 *  As of a date, the cuts split the pot as it stood then. */
public class ListPools {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf,
            SheetHistory history, PoolStore store, ObjectResponse<List<Pool>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate on = SheetHistory.asOfParam(asOf);
        if (on == null) {
            response.send(store.list(sheet, null));
            return;
        }
        var settings = history.view(sheet, on).settings();
        String pot = settings == null ? null : settings.pot();
        BigDecimal sheetPot = pot == null || pot.isBlank() ? null : new BigDecimal(pot).setScale(2);
        response.send(store.list(sheet, on, sheetPot));
    }
}
