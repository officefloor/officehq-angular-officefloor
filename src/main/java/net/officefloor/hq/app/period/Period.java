package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A period on a sheet, as stored: its name and its from and to dates, both inclusive. Closed says it
 * is closed; its closed total is the due-total fixed when it was closed (null while open).
 */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to, boolean closed,
        BigDecimal closedTotal) {
}
