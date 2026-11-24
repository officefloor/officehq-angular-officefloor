package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/claims: every claim on the sheet, newest first. */
public class ListClaims {
    public void list(@PathVariable("sheetId") String sheetId,
            @org.springframework.web.bind.annotation.RequestParam(value = "asOf", required = false) String asOf,
            net.officefloor.hq.app.statement.SheetHistory history, ClaimStore store,
            ObjectResponse<List<Claim>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf);
        response.send(on != null ? history.view(sheet, on).claims() : store.list(sheet));
    }
}
