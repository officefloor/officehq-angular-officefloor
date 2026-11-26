package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/** A validated pool member: the pool's name, the person's id and a share of 0.01 to 100.00 (two decimals). */
public record ValidPoolMember(String pool, long personId, BigDecimal share) {
}
