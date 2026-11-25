package net.officefloor.hq.app.pool;

import java.util.List;

/** A member of a pool: a person (id and name) or another pool ({@code pool} its name, personId 0 and
 *  name the pool's name), its share percent (two decimals), whether it is retired (a person with a
 *  retirement date set, whatever the date; a pool never is), and its cut of the pool's pot (two
 *  decimals; blank when the pool is unbalanced or has no pot, or the member is not current); its
 *  membership's from-date and to-date (yyyy-mm-dd, null when open) and whether those dates include
 *  the sheet's today ({@code current}; a member that is not current is left out of the pool); and,
 *  for every period whose to-date is on or before the sheet's today (by from-date), the member's cut
 *  as it stood at the end of that period ({@code periodCuts}; blank when there was none). */
public record PoolMember(long personId, String name, String share, boolean retired, String cut, String pool,
        String from, String to, boolean current, List<PeriodCut> periodCuts) implements java.io.Serializable {

    public PoolMember(long personId, String name, String share, boolean retired, String cut, String pool,
            String from, String to, boolean current) {
        this(personId, name, share, retired, cut, pool, from, to, current, List.of());
    }

    PoolMember withCut(String cut) {
        return new PoolMember(personId, name, share, retired, cut, pool, from, to, current, periodCuts);
    }

    PoolMember withPeriodCuts(List<PeriodCut> periodCuts) {
        return new PoolMember(personId, name, share, retired, cut, pool, from, to, current, periodCuts);
    }

    /** The member's key among its pool's members: the person's id, or pool-<name> for a member pool. */
    public String key() {
        return pool != null ? "pool-" + pool : "" + personId;
    }
}
