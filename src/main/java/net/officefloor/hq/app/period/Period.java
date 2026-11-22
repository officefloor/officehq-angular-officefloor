package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * A period on a sheet: a name unique on the sheet, from and to inclusive. Once closed, its
 * due-total is fixed at {@code closedTotal}, and each person's due-total for it at {@code personTotals}
 * (by person id; a person added after closing has none).
 * {@code soft} when it is soft-closed: its figures are fixed as when closed, but claims dated in it can still change
 * ({@code closed} is false).
 */
public record Period(String sheetId, String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal,
        Map<Long, BigDecimal> personTotals, boolean soft) {

    /** Whether its figures are fixed: closed, or soft-closed. */
    public boolean fixed() {
        return closed || soft;
    }

    /** Whether {@code date} falls inside this period (inclusive). */
    public boolean contains(LocalDate date) {
        return date != null && !date.isBefore(from) && !date.isAfter(to);
    }
}
