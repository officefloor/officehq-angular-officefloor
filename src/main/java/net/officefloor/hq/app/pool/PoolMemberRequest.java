package net.officefloor.hq.app.pool;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of adding a member to a pool: the signed-in user, the pool's name, the member — a person's id, or the name
 * of another pool of the sheet (memberPool) — the share percent and the optional from- and to-dates (yyyy-mm-dd).
 */
public record PoolMemberRequest(@NotBlank String user, String pool, Long personId, String memberPool, String share, String from,
        String to) {
}
