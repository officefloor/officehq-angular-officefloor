package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * A period on a sheet: a name unique on the sheet, from and to inclusive. Once closed, its
 * due-total is fixed at {@code closedTotal}, and each person's due-total for it at {@code personTotals}
 * (by person id; a person added after closing has none).
 * {@code soft} when it is soft-closed: its figures are fixed as when closed, but claims dated in it can still change
 * ({@code closed} is false). {@code cap} is the most OPEN or PENDING claims a person may have in it (null: no cap).
 * {@code personCarried} is each person's carried figure for it fixed at closing (by person id; empty while open).
 * {@code locked} when a steward has locked it: it cannot be reopened until unlocked.
 */
public record Period(String sheetId, String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal,
        Map<Long, BigDecimal> personTotals, boolean soft, Integer cap, Map<Long, BigDecimal> personCarried,
        boolean locked) {

    /** An unlocked period. */
    public Period(String sheetId, String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal,
            Map<Long, BigDecimal> personTotals, boolean soft, Integer cap, Map<Long, BigDecimal> personCarried) {
        this(sheetId, name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried, false);
    }

    /** A period with no fixed carried figures. */
    public Period(String sheetId, String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal,
            Map<Long, BigDecimal> personTotals, boolean soft, Integer cap) {
        this(sheetId, name, from, to, closed, closedTotal, personTotals, soft, cap, Map.of());
    }

    /** A period with no cap on open claims. */
    public Period(String sheetId, String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal,
            Map<Long, BigDecimal> personTotals, boolean soft) {
        this(sheetId, name, from, to, closed, closedTotal, personTotals, soft, null);
    }

    /** Whether its figures are fixed: closed, or soft-closed. */
    public boolean fixed() {
        return closed || soft;
    }

    /** Whether {@code date} falls inside this period (inclusive). */
    public boolean contains(LocalDate date) {
        return date != null && !date.isBefore(from) && !date.isAfter(to);
    }
}
