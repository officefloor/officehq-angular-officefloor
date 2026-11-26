package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;

/**
 * A validated pool member: the pool's name, either the person's id (memberPool null) or the member pool's name
 * (personId null), and a share of 0.01 to 100.00 (two decimals).
 */
public record ValidPoolMember(String pool, Long personId, String memberPool, BigDecimal share) {
}
