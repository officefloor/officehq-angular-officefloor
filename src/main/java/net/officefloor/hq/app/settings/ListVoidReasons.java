package net.officefloor.hq.app.settings;

import java.util.List;
import net.officefloor.hq.app.statement.SheetHistory;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/sheets/{sheetId}/void-reasons: the sheet's void reasons, in the order added, with their counts
 *  (viewed as of a date: the counts of the claims VOID as the sheet stood then). */
public class ListVoidReasons {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf, SheetHistory history,
            VoidReasonStore store, ObjectResponse<List<VoidReason>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = SheetHistory.asOfParam(asOf);
        if (on == null) {
            response.send(store.list(sheet));
            return;
        }
        java.util.Set<Long> voided = new java.util.HashSet<>();
        for (net.officefloor.hq.app.claim.Claim c : history.view(sheet, on).claims())
            if ("VOID".equals(c.status())) voided.add(c.id());
        java.util.Map<Long, String> reasons = store.voidReasons(sheet);
        response.send(store.reasons(sheet).stream().map(r -> new VoidReason(r, (int) voided.stream()
                .filter(id -> r.equals(reasons.get(id))).count())).toList());
    }
}
