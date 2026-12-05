package net.officefloor.hq.app.pool;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.history.AsOfView;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.history.SheetSnapshot;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Responds with the sheet's pools and their members, in the order added (none for a sheet never used); at the
 * screen's as-of date, as they stood at the end of it.
 */
public class RespondWithPools {
    public void respond(@PathVariable("sheetId") String sheetId, HttpServletRequest request, PoolRepository repository,
            SheetHistory history, ObjectResponse<List<PoolResponse>> response) {
        String sheet = sheetId.trim();
        LocalDate asOf = AsOfView.of(request);
        if (asOf != null) {
            SheetSnapshot then = history.asOfOrEmpty(sheet, asOf);
            // a snapshot taken before pools were kept shows the pools as they stand
            response.send(then.pools() != null ? then.pools() : repository.list(sheet));
            return;
        }
        response.send(repository.list(sheet));
    }
}
