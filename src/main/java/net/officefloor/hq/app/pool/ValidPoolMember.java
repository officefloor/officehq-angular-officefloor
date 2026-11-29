package net.officefloor.hq.app.pool;

import java.math.BigDecimal;

/** A checked add of a pool member: who adds it, the sheet, the pool, the person and the share. */
public record ValidPoolMember(String user, String sheetId, long poolId, String poolName, long personId,
        String personName, BigDecimal share) {
}
