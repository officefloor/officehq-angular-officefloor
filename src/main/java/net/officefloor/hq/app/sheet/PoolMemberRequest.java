package net.officefloor.hq.app.sheet;

/**
 * The body of adding a member to a pool: the pool's name, the member (a person's id, or another pool's name as
 * memberPool) and the share percent.
 */
public record PoolMemberRequest(String pool, Long personId, String memberPool, String share) {
}
