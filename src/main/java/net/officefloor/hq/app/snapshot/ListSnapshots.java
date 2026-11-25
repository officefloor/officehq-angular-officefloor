package net.officefloor.hq.app.snapshot;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/sheets/{sheetId}/snapshots: every person's snapshot lines, oldest first (as of a date:
 *  only those of days before it). */
public class ListSnapshots {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf, SnapshotStore store,
            ObjectResponse<List<PersonSnapshot>> response) {
        String sheet = sheetId == null ? "" : sheetId.trim();
        java.time.LocalDate on = net.officefloor.hq.app.statement.SheetHistory.asOfParam(asOf);
        response.send(store.list(sheet, on));
    }
}
