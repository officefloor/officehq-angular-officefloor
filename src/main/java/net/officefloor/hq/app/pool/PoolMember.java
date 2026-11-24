package net.officefloor.hq.app.pool;

/** A member of a pool: the person (id and name), their share percent (two decimals), whether they
 *  are retired (a retirement date set, whatever the date), and their cut of the sheet's pot (two
 *  decimals; blank when the pool is unbalanced or the sheet has no pot). */
public record PoolMember(long personId, String name, String share, boolean retired, String cut) {

    PoolMember withCut(String cut) {
        return new PoolMember(personId, name, share, retired, cut);
    }
}
