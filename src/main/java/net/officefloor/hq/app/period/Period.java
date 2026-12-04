package net.officefloor.hq.app.period;

import java.util.Map;

/**
 * A period of a sheet as the screen sees it: its name and its from and to dates (yyyy-mm-dd), inclusive;
 * closed, and closedTotal: its due-total fixed when it was closed (two decimals; null while open);
 * personTotals: each person's due-total for it fixed when it was closed, by person id (empty while open;
 * a person absent from it shows 0.00); personCarried: each person's carried figure for it fixed when it was
 * closed, by person id (empty while open; a person absent from it shows 0.00); soft: whether it is soft-closed (closed, with its figures fixed, but
 * claims dated in it can still change); cap: the most OPEN or PENDING claims
 * a person may have in it (null: no cap); openings: each person's opening figure pasted for it, by person
 * id (absent: none), which adds to their carried figure for it while it is open; locked: whether a steward
 * has locked it (a locked period cannot be reopened).
 */
public record Period(String name, String from, String to, boolean closed, String closedTotal,
        Map<Long, String> personTotals, boolean soft, Integer cap, Map<Long, String> personCarried,
        Map<Long, String> openings, boolean locked) {

    /** This period with its locked flag set as given. */
    public Period withLocked(boolean locked) {
        return new Period(name, from, to, closed, closedTotal, personTotals, soft, cap, personCarried, openings, locked);
    }
}
