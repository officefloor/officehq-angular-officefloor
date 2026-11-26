package net.officefloor.hq.app.sheet;

/** Body of adding a member to a pool: the pool's name, the person's id and the share percent. */
public record PoolMemberRequest(String pool, Long personId, String share) {
}
