package net.officefloor.hq.app.sheet;

/**
 * Body of adding a member to a pool: the pool's name, then either the person's id or the name of another pool of the
 * sheet (memberPool), the share percent, and the optional from- and to-dates (yyyy-mm-dd) of the membership.
 */
public record PoolMemberRequest(String pool, Long personId, String memberPool, String share, String from, String to) {
}
