package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's claims, newest first. */
public class ListClaims {
    public void list(@PathVariable("sheetId") String sheetId, ClaimRepository claims,
            ObjectResponse<List<ClaimResponse>> response) throws InvalidSheetException {
        response.send(claims.list(SheetIds.id(sheetId)));
    }
}
