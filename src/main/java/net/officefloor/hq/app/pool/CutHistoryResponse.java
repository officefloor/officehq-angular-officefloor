package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.hq.app.person.HoldInterval;

/**
 * A period whose to-date is on or before the sheet's today, with what a member's cut in it depends on as
 * it stood at the end of its to-date: the pot then (two decimals; null: none), the pools and their
 * members then, and the people then (their retirement and holds). The cuts are worked out from these
 * the same way as the live ones, with the to-date as the sheet's today.
 */
public record CutHistoryResponse(String period, String to, String pot, List<PoolResponse> pools,
        List<Person> people) {

    /** A person as the cuts need them: retired (any date) or held on a day pauses their cut. */
    public record Person(long id, String name, String retiredFrom, List<HoldInterval> holds) {
    }
}
