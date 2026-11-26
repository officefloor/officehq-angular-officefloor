package net.officefloor.hq.app.sheet;

/** A member of a pool: a person (personId and name; pool null) or another pool of the sheet (pool and name its name,
 *  personId null), the share percent (two decimals), whether the person is retired (a pool never is), the cut of the
 *  pool's pot (two decimals; null when the pool is unbalanced, has no pot, or the member is not active), and whether
 *  the membership's dates include the sheet's today (a member that is not active is left out of the pool). */
public record PoolMember(Long personId, String pool, String name, String share, boolean retired, String cut,
        boolean active) {
    public PoolMember(Long personId, String pool, String name, String share, boolean retired, boolean active) {
        this(personId, pool, name, share, retired, null, active);
    }

    public PoolMember withCut(String cut) {
        return new PoolMember(personId, pool, name, share, retired, cut, active);
    }
}
