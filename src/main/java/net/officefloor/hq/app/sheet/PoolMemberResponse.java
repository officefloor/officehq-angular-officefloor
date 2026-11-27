package net.officefloor.hq.app.sheet;

/**
 * A member of a pool: the person's id and name, the share percent (two decimals), whether they are retired and
 * their cut of the sheet's pot (two decimals; null when the pool is not balanced or the sheet has no pot).
 */
public record PoolMemberResponse(long personId, String name, String share, boolean retired, String cut) {

    PoolMemberResponse withCut(String cut) {
        return new PoolMemberResponse(personId, name, share, retired, cut);
    }
}
