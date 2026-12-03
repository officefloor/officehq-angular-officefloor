package net.officefloor.hq.app.period;

import java.util.Map;

/**
 * A period as the screen shows it: its name and its from and to dates (yyyy-mm-dd), both inclusive,
 * whether it is closed, the due-total fixed when it was closed (null while open), and each person's
 * due-total for it fixed when it was closed, by person id (empty while open), and whether
 * it is soft-closed (its figures fixed as for a close, but its claims can still be changed; not closed),
 * and the most OPEN or PENDING claims a person may have in it (null for no cap), and each person's carried
 * figure for it fixed when it was closed or soft-closed, by person id (empty while open), and each person's
 * opening balance for it (the amounts pasted as opening balances, added to their carried figure), by person id,
 * and whether a steward has locked it (a locked period cannot be reopened), and the order it was added in
 * on its sheet (a larger number was added later; 0 when not known).
 */
public record PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
        Map<Long, String> personTotals, boolean soft, Integer cap, Map<Long, String> personCarried,
        Map<Long, String> personOpening, boolean locked, long added) {

    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<Long, String> personTotals, boolean soft, Integer cap, Map<Long, String> personCarried,
            Map<Long, String> personOpening, boolean locked) {
        this(name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried, personOpening, locked, 0L);
    }

    /** The same period, with the order it was added in. */
    public PeriodResponse withAdded(long added) {
        return new PeriodResponse(name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried,
                personOpening, locked, added);
    }

    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<Long, String> personTotals, boolean soft, Integer cap, Map<Long, String> personCarried,
            Map<Long, String> personOpening) {
        this(name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried, personOpening, false);
    }

    /** The same period, locked or not. */
    public PeriodResponse withLocked(boolean locked) {
        return new PeriodResponse(name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried,
                personOpening, locked, added);
    }

    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<Long, String> personTotals, boolean soft, Integer cap, Map<Long, String> personCarried) {
        this(name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried, Map.of());
    }

    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<Long, String> personTotals, boolean soft, Integer cap) {
        this(name, from, to, closed, closedTotal, personTotals, soft, cap, Map.of());
    }

    public PeriodResponse(String name, String from, String to, boolean closed, String closedTotal,
            Map<Long, String> personTotals, boolean soft) {
        this(name, from, to, closed, closedTotal, personTotals, soft, null);
    }

    /** Whether its figures are fixed: closed, or soft-closed. */
    public boolean fixed() {
        return closed || soft;
    }
}
