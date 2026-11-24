package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/claims: every claim on the sheet, newest first. */
public class ListClaims {
    public void list(@PathVariable("sheetId") String sheetId, ClaimStore store,
            ObjectResponse<List<Claim>> response) {
        response.send(store.list(sheetId == null ? "" : sheetId.trim()));
    }
}
