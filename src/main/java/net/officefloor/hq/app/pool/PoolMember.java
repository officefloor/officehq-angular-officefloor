package net.officefloor.hq.app.pool;

/** A member of a pool: a person (id and name) or another pool ({@code pool} its name, personId 0 and
 *  name the pool's name), its share percent (two decimals), whether it is retired (a person with a
 *  retirement date set, whatever the date; a pool never is), and its cut of the pool's pot (two
 *  decimals; blank when the pool is unbalanced or has no pot). */
public record PoolMember(long personId, String name, String share, boolean retired, String cut, String pool) {

    PoolMember withCut(String cut) {
        return new PoolMember(personId, name, share, retired, cut, pool);
    }
}
