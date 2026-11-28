package net.officefloor.hq.app.period;

import java.util.Map;

/**
 * A period as the screen reads it: its name, its from and to dates (yyyy-mm-dd, inclusive), whether
 * it is closed, the due-total fixed when it was closed (null while open), and each person's due-total
 * fixed then (by person id; empty while open — a person missing from it shows 0.00).
 */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
        Map<String, String> personTotals) {
}
