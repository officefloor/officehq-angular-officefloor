package net.officefloor.hq.app.pool;

import java.math.BigDecimal;

/** A member being added to a pool: the pool's name, the person's id and the share (two decimals). */
public record NewPoolMember(String pool, Long personId, BigDecimal share) {
}
