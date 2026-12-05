package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.Map;

/**
 * A period on a sheet: a name unique on the sheet and a from and to date, both inclusive; once closed, its
 * due-total (in cents) is fixed as it was when closed, as is each person's due-total for it (by person id; a
 * person without one shows 0.00). A soft-closed period ({@code closed} and {@code soft}) has its figures fixed
 * the same way, but claims due by inside it can still be added and changed. Its cap (null: none) is the most
 * OPEN or PENDING claims a person may have in it: opening one beyond that is refused. Closing or soft-closing it
 * also fixes each person's carried figure for it (by person id; a person without one shows 0.00); reopening
 * makes them live again. A steward may lock it ({@code locked}): a locked period cannot be reopened. Closing or
 * soft-closing it fixes every pool member's cut for it as it stood at that moment ({@code frozenPools}; null while
 * open, or for an older snapshot); reopening makes them live again.
 */
public record Period(long id, String sheetId, String name, LocalDate from, LocalDate to, boolean closed,
        Long closedTotalCents, Map<Long, Long> personTotalCents, boolean soft, Integer cap, Map<Long, Long> personCarriedCents,
        boolean locked, net.officefloor.hq.app.pool.FrozenPools frozenPools)
        implements java.io.Serializable {

    public Period(long id, String sheetId, String name, LocalDate from, LocalDate to, Integer cap) {
        this(id, sheetId, name, from, to, false, null, Map.of(), false, cap, Map.of(), false, null);
    }

    /** Whether the period is fully closed: no claim due by inside it (a claim belongs to the period of its due-by) can be added or changed. */
    public boolean hardClosed() {
        return closed && !soft;
    }

    /** Whether this period shares a day with the dates from..to (inclusive). */
    public boolean overlaps(LocalDate otherFrom, LocalDate otherTo) {
        return !from.isAfter(otherTo) && !otherFrom.isAfter(to);
    }

    /** Whether the date falls inside this period (inclusive). */
    public boolean contains(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    /**
     * This period closed with each person's due-total and carried figure (by person id) fixed, and its own
     * due-total as their sum.
     */
    public Period closedWith(Map<Long, Long> personTotals, Map<Long, Long> personCarried,
            net.officefloor.hq.app.pool.FrozenPools pools) {
        long total = personTotals.values().stream().mapToLong(Long::longValue).sum();
        return new Period(id, sheetId, name, from, to, true, total, Map.copyOf(personTotals), false, cap,
                Map.copyOf(personCarried), locked, pools);
    }

    /**
     * This period soft-closed with each person's due-total and carried figure (by person id) fixed, and its own
     * due-total as their sum.
     */
    public Period softClosedWith(Map<Long, Long> personTotals, Map<Long, Long> personCarried,
            net.officefloor.hq.app.pool.FrozenPools pools) {
        long total = personTotals.values().stream().mapToLong(Long::longValue).sum();
        return new Period(id, sheetId, name, from, to, true, total, Map.copyOf(personTotals), true, cap,
                Map.copyOf(personCarried), locked, pools);
    }

    /** Each person's carried figure fixed at closing (by person id); empty while open (or for an older snapshot). */
    public Map<Long, Long> carriedCents() {
        return personCarriedCents == null ? Map.of() : personCarriedCents;
    }

    /** This period reopened: its due-total live again. */
    public Period reopened() {
        return new Period(id, sheetId, name, from, to, false, null, Map.of(), false, cap, Map.of(), locked, null);
    }

    /** This period locked or unlocked. */
    public Period withLocked(boolean lock) {
        return new Period(id, sheetId, name, from, to, closed, closedTotalCents, personTotalCents, soft, cap,
                personCarriedCents, lock, frozenPools);
    }
}
