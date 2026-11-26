package net.officefloor.hq.app.sheet;

/** A member of a pool: a person (personId and name; pool null) or another pool of the sheet (pool and name its name,
 *  personId null), the share percent (two decimals), whether the person is retired (a pool never is), and the cut of
 *  the pool's pot (two decimals; null when the pool is unbalanced or has no pot). */
public record PoolMember(Long personId, String pool, String name, String share, boolean retired, String cut) {
    public PoolMember(Long personId, String pool, String name, String share, boolean retired) {
        this(personId, pool, name, share, retired, null);
    }

    public PoolMember withCut(String cut) {
        return new PoolMember(personId, pool, name, share, retired, cut);
    }
}
