package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Close a period: its due-total now is fixed from then on, and no claim dated inside it can be added,
 * edited, opened, settled or voided. A refused close writes nothing.
 */
public class ClosePeriod {
    public void close(@PathVariable("sheetId") String sheetId, @RequestBody ClosePeriodRequest request,
            PeriodRepository periods, Rollup rollup, Audit audit,
            ObjectResponse<PeriodResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String name = request == null || request.name() == null ? "" : request.name().trim();
        periods.lockSheet(id);
        PeriodResponse period = periods.find(id, name);
        if (period == null) throw new InvalidSheetException("No such period.");
        if (period.closed()) throw new InvalidSheetException("Period " + name + " is already closed.");
        BigDecimal total = rollup.periodDue(id, LocalDate.parse(period.from()), LocalDate.parse(period.to()));
        periods.close(id, name, total);
        audit.record("PERIOD_CLOSED sheet=" + id + " by=" + by + " period=" + name + " total=" + total.toPlainString());
        response.send(new PeriodResponse(name, period.from(), period.to(), true, total.toPlainString()));
    }
}
