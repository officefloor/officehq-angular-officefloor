package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Close a period: its due-total now is fixed from then on, and no claim dated inside it can be added,
 * edited, opened, settled or voided. A soft-closed period can be closed too, fixing its figures afresh.
 * A refused close writes nothing.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @RequestBody ClosePeriodRequest request,
            PeriodRepository periods, net.officefloor.hq.app.setting.SettingRepository settings, Rollup rollup, Audit audit,
            ObjectResponse<PeriodResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        settings.refuseViewer(id, by);
        String name = request == null || request.name() == null ? "" : request.name().trim();
        periods.lockSheet(id);
        PeriodResponse period = periods.find(id, name);
        if (period == null) throw new InvalidSheetException("No such period.");
        if (!settings.allowed(id, "close", by))
            throw new InvalidSheetException("Your role may not close a period.");
        if (period.closed()) throw new InvalidSheetException("Period " + name + " is already closed.");
        response.send(PeriodCloser.closeNow(id, by, period, periods, rollup, audit, false));
    }
}
