package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A period on a sheet: a name unique on the sheet, from and to inclusive. Once closed, its
 * due-total is fixed at {@code closedTotal}.
 */
public record Period(String sheetId, String name, LocalDate from, LocalDate to, boolean closed, BigDecimal closedTotal) {

    /** Whether {@code date} falls inside this period (inclusive). */
    public boolean contains(LocalDate date) {
        return date != null && !date.isBefore(from) && !date.isAfter(to);
    }
}
