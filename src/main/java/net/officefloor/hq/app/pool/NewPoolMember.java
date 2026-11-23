package net.officefloor.hq.app.pool;

import java.math.BigDecimal;

/** A member being added to a pool: the pool's name, the person's id (null when the member is a pool),
 *  the share (two decimals) and the member pool's name (null when the member is a person). */
public record NewPoolMember(String pool, Long personId, BigDecimal share, String memberPool) {
}
