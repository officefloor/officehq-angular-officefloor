package net.officefloor.hq.app.period;

import java.util.Map;

/**
 * A period as the screen reads it: its name, its from and to dates (yyyy-mm-dd, inclusive), whether
 * it is closed, the due-total fixed when it was closed (null while open), and each person's due-total
 * fixed then (by person id; empty while open — a person missing from it shows 0.00), and whether it is
 * soft-closed (not closed, but its due-total and each person's are fixed as for a closed one), and its
 * cap on OPEN or PENDING claims per person (null for none), and each person's carried figure fixed when
 * it was closed or soft-closed (by person id; empty while open — a person missing from it shows 0.00),
 * and each person's opening balance for it (by person id; part of their live carried figure; a person
 * missing from it has none).
 */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
        Map<String, String> personTotals, boolean soft, Integer cap, Map<String, String> personCarried,
        Map<String, String> personOpening) {

    /** A period with no opening balances. */
    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<String, String> personTotals, boolean soft, Integer cap, Map<String, String> personCarried) {
        this(name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried, Map.of());
    }

    /** A period with no carried figures fixed. */
    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<String, String> personTotals, boolean soft, Integer cap) {
        this(name, from, to, closed, closedTotal, personTotals, soft, cap, Map.of());
    }

    /** A period with no cap. */
    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<String, String> personTotals, boolean soft) {
        this(name, from, to, closed, closedTotal, personTotals, soft, null);
    }

    /** A period that is not soft-closed. */
    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<String, String> personTotals) {
        this(name, from, to, closed, closedTotal, personTotals, false);
    }
}
