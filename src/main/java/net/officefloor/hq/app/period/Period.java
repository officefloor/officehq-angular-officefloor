package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A period on a sheet, as stored: its name and its from and to dates, both inclusive. Closed says it
 * is closed; its closed total is the due-total fixed when it was closed (null while open); its person totals
 * are each person's due-total for it fixed then, by person id (empty while open); its person carried are each person's carried figure for it fixed
 * then (empty while open). Soft says a closed
 * period is soft-closed: its figures are fixed but claims dated inside it can still change. Cap is the most
 * OPEN or PENDING claims one person may have in it (null for no cap).
 */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to, boolean closed,
        BigDecimal closedTotal, java.util.Map<Long, BigDecimal> personTotals, boolean soft, Integer cap,
        java.util.Map<Long, BigDecimal> personCarried) {

    /** A period with no carried figures fixed. */
    public Period(long id, String sheetId, String name, LocalDate from, LocalDate to, boolean closed,
            BigDecimal closedTotal, java.util.Map<Long, BigDecimal> personTotals, boolean soft, Integer cap) {
        this(id, sheetId, name, from, to, closed, closedTotal, personTotals, soft, cap, java.util.Map.of());
    }

    /** The period with each person's fixed due-total (empty while open). */
    public Period withPersonTotals(java.util.Map<Long, BigDecimal> totals) {
        return new Period(id, sheetId, name, from, to, closed, closedTotal, totals, soft, cap, personCarried);
    }

    /** The period with each person's fixed carried figure (empty while open). */
    public Period withPersonCarried(java.util.Map<Long, BigDecimal> carried) {
        return new Period(id, sheetId, name, from, to, closed, closedTotal, personTotals, soft, cap, carried);
    }
}
