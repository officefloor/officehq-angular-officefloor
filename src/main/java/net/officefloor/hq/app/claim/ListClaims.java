package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's claims, newest first. */
public class ListClaims {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history, ClaimRepository claims,
            ObjectResponse<List<ClaimResponse>> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> claims.list(id), jdbc -> new ClaimRepository(jdbc).list(id)));
    }
}
