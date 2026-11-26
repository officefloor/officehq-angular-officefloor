package net.officefloor.hq.app.sheet;

/** A member of a pool: the person (id and name), their share percent (two decimals), whether they are retired, and
 *  their cut of the sheet's pot (two decimals; null when the pool is unbalanced or the sheet has no pot). */
public record PoolMember(long personId, String name, String share, boolean retired, String cut) {
    public PoolMember(long personId, String name, String share, boolean retired) {
        this(personId, name, share, retired, null);
    }

    public PoolMember withCut(String cut) {
        return new PoolMember(personId, name, share, retired, cut);
    }
}
