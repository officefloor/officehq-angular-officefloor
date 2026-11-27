package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A stored period of a sheet: its name, its from and to dates, inclusive, whether it is closed and, when
 * closed, the due-total it had when it was closed, and whether it is soft-closed (figures fixed, claims still change),
 * its cap on OPEN or PENDING claims per person (null when none), and whether a steward locked it (a locked period
 * cannot be reopened).
 */
record Period(String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal, boolean soft,
        Integer cap, boolean locked) {

    Period(String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal, boolean soft,
            Integer cap) {
        this(name, from, to, closed, closedTotal, soft, cap, false);
    }

    /** Whether its figures are fixed: closed or soft-closed. */
    boolean fixed() {
        return closed || soft;
    }

    /** The period with its figures live (as if neither closed nor soft-closed). */
    Period live() {
        return new Period(name, from, to, false, null, false, cap, locked);
    }

    boolean contains(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    /** The name of the period among {@code periods} containing {@code date}; null when none does. */
    static String of(List<Period> periods, LocalDate date) {
        for (Period p : periods) {
            if (p.contains(date)) {
                return p.name();
            }
        }
        return null;
    }
}
