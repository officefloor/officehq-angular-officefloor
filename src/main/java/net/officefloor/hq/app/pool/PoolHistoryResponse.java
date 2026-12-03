package net.officefloor.hq.app.pool;

import java.util.List;
import net.officefloor.hq.app.person.HoldFrom;

/** The pools as they stood at the end of each period ended by the sheet's today. */
public record PoolHistoryResponse(List<PeriodPools> periods) {

    /** A person as they stood then: their retirement date (null when not retired) and their holds. */
    public record PersonThen(long id, String retiredFrom, List<HoldFrom> holds) {
    }

    /**
     * The pools, the people and the pot as they stood for the period (its to-date given): at the end of its
     * to-date (its today then), or — once it is closed or soft-closed — at the moment it was (today the sheet's
     * today then).
     */
    public record PeriodPools(String period, String today, String to, String pot, List<PoolResponse> pools,
            List<PersonThen> people) {
    }
}
