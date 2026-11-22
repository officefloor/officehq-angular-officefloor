package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A validated member to add to a sheet's pool by a user: the person (id and name) and the share percent; or, when
 * memberPool is set, another pool (personId 0, personName the pool's name).
 */
public record PoolMemberChange(String sheetId, String user, String pool, long personId, String personName, BigDecimal share,
        String memberPool, LocalDate from, LocalDate to) {
}
