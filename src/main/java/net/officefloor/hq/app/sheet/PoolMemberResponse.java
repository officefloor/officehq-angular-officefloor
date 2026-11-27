package net.officefloor.hq.app.sheet;

/**
 * A member of a pool: a person (personId set, pool null) or another pool (pool its name, personId null); the name
 * shown, the share percent (two decimals), whether they are retired (never for a pool), their cut of the pool's
 * pot (two decimals; null when the pool is not balanced or has no pot, or the member is not current), the
 * membership's from and to dates (null = open) and whether it is current (its dates include the sheet's today; a
 * member not current is left out of the pool's total, its balance and its cuts).
 */
public record PoolMemberResponse(Long personId, String pool, String name, String share, boolean retired, String cut,
        String from, String to, boolean current) {

    PoolMemberResponse withCut(String cut) {
        return new PoolMemberResponse(personId, pool, name, share, retired, cut, from, to, current);
    }
}
