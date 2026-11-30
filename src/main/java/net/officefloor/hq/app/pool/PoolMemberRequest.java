package net.officefloor.hq.app.pool;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a member to a pool: the signed-in user, the pool's name, the person's id and the share percent. */
public record PoolMemberRequest(@NotBlank String user, String pool, Long personId, String share) {
}
