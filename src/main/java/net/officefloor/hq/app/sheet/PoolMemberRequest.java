package net.officefloor.hq.app.sheet;

/**
 * The body of adding a member to a pool: the pool's name, the member (a person's id, or another pool's name as
 * memberPool), the share percent and the optional from and to dates (yyyy-MM-dd; blank = open) of the membership.
 */
public record PoolMemberRequest(String pool, Long personId, String memberPool, String share, String from, String to) {
}
