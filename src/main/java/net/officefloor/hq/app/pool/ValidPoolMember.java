package net.officefloor.hq.app.pool;

import java.math.BigDecimal;

/**
 * A checked add of a pool member: who adds it, the sheet, the pool, the member (a person, or another
 * pool when memberPoolId is set; memberName is the person's or pool's name) and the share.
 */
public record ValidPoolMember(String user, String sheetId, long poolId, String poolName, Long personId,
        Long memberPoolId, String memberName, BigDecimal share) {
}
