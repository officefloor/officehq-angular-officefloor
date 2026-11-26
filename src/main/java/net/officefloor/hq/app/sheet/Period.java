package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A stored period of a sheet: its name, its from and to dates, inclusive, whether it is closed and, when
 * closed, the due-total it had when it was closed.
 */
record Period(String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal) {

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
