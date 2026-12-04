package net.officefloor.hq.app.period;

import java.util.Map;

/**
 * A period of a sheet as the screen sees it: its name and its from and to dates (yyyy-mm-dd), inclusive;
 * closed, and closedTotal: its due-total fixed when it was closed (two decimals; null while open);
 * personTotals: each person's due-total for it fixed when it was closed, by person id (empty while open;
 * a person absent from it shows 0.00); personCarried: each person's carried figure for it fixed when it was
 * closed, by person id (empty while open; a person absent from it shows 0.00); soft: whether it is soft-closed (closed, with its figures fixed, but
 * claims dated in it can still change); cap: the most OPEN or PENDING claims
 * a person may have in it (null: no cap).
 */
public record Period(String name, String from, String to, boolean closed, String closedTotal,
        Map<Long, String> personTotals, boolean soft, Integer cap, Map<Long, String> personCarried) {
}
