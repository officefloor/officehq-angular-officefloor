package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A period on a sheet, as stored: its name and its from and to dates, both inclusive. Closed says it
 * is closed; its closed total is the due-total fixed when it was closed (null while open); its person totals
 * are each person's due-total for it fixed then, by person id (empty while open). Soft says a closed
 * period is soft-closed: its figures are fixed but claims dated inside it can still change. Cap is the most
 * OPEN or PENDING claims one person may have in it (null for no cap).
 */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to, boolean closed,
        BigDecimal closedTotal, java.util.Map<Long, BigDecimal> personTotals, boolean soft, Integer cap) {

    /** The period with each person's fixed due-total (empty while open). */
    public Period withPersonTotals(java.util.Map<Long, BigDecimal> totals) {
        return new Period(id, sheetId, name, from, to, closed, closedTotal, totals, soft, cap);
    }
}
