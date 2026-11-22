package net.officefloor.hq.app.pool;

import java.math.BigDecimal;

/** A validated member to add to a sheet's pool by a user: the person (id and name) and the share percent. */
public record PoolMemberChange(String sheetId, String user, String pool, long personId, String personName, BigDecimal share) {
}
