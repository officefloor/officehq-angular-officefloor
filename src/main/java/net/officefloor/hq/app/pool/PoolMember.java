package net.officefloor.hq.app.pool;

/** A member of a pool: a person (id and name) or another pool ({@code pool} its name, personId 0 and
 *  name the pool's name), its share percent (two decimals), whether it is retired (a person with a
 *  retirement date set, whatever the date; a pool never is), and its cut of the pool's pot (two
 *  decimals; blank when the pool is unbalanced or has no pot, or the member is not current); its
 *  membership's from-date and to-date (yyyy-mm-dd, null when open) and whether those dates include
 *  the sheet's today ({@code current}; a member that is not current is left out of the pool). */
public record PoolMember(long personId, String name, String share, boolean retired, String cut, String pool,
        String from, String to, boolean current) {

    PoolMember withCut(String cut) {
        return new PoolMember(personId, name, share, retired, cut, pool, from, to, current);
    }
}
