package net.officefloor.hq.app.sheet;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the loaded sheet and its last bulk-settle batch; at the screen's as-of date, archived as it stood at the end of it. */
public class RespondWithSheet {
    public void respond(@Val Sheet sheet, HttpServletRequest request, SheetHistory history, ClaimRepository claims,
            ObjectResponse<Sheet> response) {
        LocalDate asOf = AsOfView.of(request);
        response.send(asOf == null ? sheet.withLastBatch(claims.lastSettleBatch(sheet.id()))
                : new Sheet(sheet.id(), sheet.today(), history.asOfOrEmpty(sheet.id(), asOf).archived()));
    }
}
