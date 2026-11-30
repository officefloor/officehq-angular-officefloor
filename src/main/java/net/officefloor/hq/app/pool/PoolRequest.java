package net.officefloor.hq.app.pool;

import jakarta.validation.constraints.NotBlank;

/** Body of adding a pool: the signed-in user and the pool's name. */
public record PoolRequest(@NotBlank String user, String name) {
}
