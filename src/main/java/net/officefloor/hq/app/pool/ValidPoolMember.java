package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A checked add of a pool member: who adds it, the sheet, the pool, the member (a person, or another
 * pool when memberPoolId is set; memberName is the person's or pool's name), the share and the
 * membership's from- and to-dates (each null when not given).
 */
public record ValidPoolMember(String user, String sheetId, long poolId, String poolName, Long personId,
        Long memberPoolId, String memberName, BigDecimal share, LocalDate from, LocalDate to) {
}
