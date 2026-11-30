package net.officefloor.hq.app.pool;

import java.math.BigDecimal;

/** A member to add that passed validation: the pool's name, the person and a share in range (two decimals). */
public record ValidPoolMember(String user, String pool, long personId, BigDecimal share) {
}
