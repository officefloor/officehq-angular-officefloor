package net.officefloor.hq.app.sheet;

import java.util.Map;

/** A member of a pool: a person (personId and name; pool null) or another pool of the sheet (pool and name its name,
 *  personId null), the share percent (two decimals), whether the person is retired (a pool never is), the cut of the
 *  pool's pot (two decimals; null when the pool is unbalanced, has no pot, or the member is not active), whether
 *  the membership's dates include the sheet's today (a member that is not active is left out of the pool), and
 *  periodCuts: for each period whose to-date is on or before the sheet's today, by period name, the member's cut as it
 *  stood at the end of that period (null when there was none). */
public record PoolMember(Long personId, String pool, String name, String share, boolean retired, String cut,
        boolean active, Map<String, String> periodCuts) {
    public PoolMember(Long personId, String pool, String name, String share, boolean retired, boolean active) {
        this(personId, pool, name, share, retired, null, active, null);
    }

    public PoolMember withCut(String cut) {
        return new PoolMember(personId, pool, name, share, retired, cut, active, periodCuts);
    }

    public PoolMember withPeriodCuts(Map<String, String> periodCuts) {
        return new PoolMember(personId, pool, name, share, retired, cut, active, periodCuts);
    }

    /** The key matching this member across pool builds: the person id, or the member pool's name. */
    public String key() {
        return personId != null ? "person:" + personId : "pool:" + pool;
    }
}
