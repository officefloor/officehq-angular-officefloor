package net.officefloor.hq.app.pool;

import java.math.BigDecimal;

/** A member added to a pool: the pool's name, the person's name and the share (two decimals). */
public record AddedPoolMember(String pool, String name, BigDecimal share) {
}
