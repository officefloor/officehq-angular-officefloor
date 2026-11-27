package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A member of a pool: a person (personId set, pool null) or another pool (pool its name, personId null); the name
 * shown, the share percent (two decimals), whether they are retired (never for a pool), their cut of the pool's
 * pot (two decimals; null when the pool is not balanced or has no pot, or the member is not current), the
 * membership's from and to dates (null = open) and whether it is current (its dates include the sheet's today; a
 * member not current is left out of the pool's total, its balance and its cuts). history holds, for every period
 * whose to-date is on or before the sheet's today, or that is closed or soft-closed (in date order), the member's
 * cut for that period (null when there was none): for a closed or soft-closed period the cut fixed at the moment it
 * was closed, otherwise as it stood at the end of the period.
 */
public record PoolMemberResponse(Long personId, String pool, String name, String share, boolean retired, String cut,
        String from, String to, boolean current, List<PoolCutResponse> history) {

    public PoolMemberResponse(Long personId, String pool, String name, String share, boolean retired, String cut,
            String from, String to, boolean current) {
        this(personId, pool, name, share, retired, cut, from, to, current, List.of());
    }

    PoolMemberResponse withCut(String cut) {
        return new PoolMemberResponse(personId, pool, name, share, retired, cut, from, to, current, history);
    }

    PoolMemberResponse withHistory(List<PoolCutResponse> history) {
        return new PoolMemberResponse(personId, pool, name, share, retired, cut, from, to, current, history);
    }

    /** The member's key within its pool: the person's id, or pool-<name> for a pool. */
    String key() {
        return pool != null ? "pool-" + pool : "" + personId;
    }
}
