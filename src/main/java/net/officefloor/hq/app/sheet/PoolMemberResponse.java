package net.officefloor.hq.app.sheet;

/**
 * A member of a pool: a person (personId set, pool null) or another pool (pool its name, personId null); the name
 * shown, the share percent (two decimals), whether they are retired (never for a pool) and their cut of the pool's
 * pot (two decimals; null when the pool is not balanced or has no pot).
 */
public record PoolMemberResponse(Long personId, String pool, String name, String share, boolean retired, String cut) {

    PoolMemberResponse withCut(String cut) {
        return new PoolMemberResponse(personId, pool, name, share, retired, cut);
    }
}
