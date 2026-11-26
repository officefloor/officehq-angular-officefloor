package net.officefloor.hq.app.sheet;

/**
 * Body of adding a member to a pool: the pool's name, then either the person's id or the name of another pool of the
 * sheet (memberPool), and the share percent.
 */
public record PoolMemberRequest(String pool, Long personId, String memberPool, String share) {
}
