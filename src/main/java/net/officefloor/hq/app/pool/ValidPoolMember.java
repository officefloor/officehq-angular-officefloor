package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A member to add that passed validation: the pool's name, the member — a person (personId) or another pool's
 * name (memberPool, else null) — and a share in range (two decimals), and the optional from- and to-dates of the membership (null when not given).
 */
public record ValidPoolMember(String user, String pool, Long personId, String memberPool, BigDecimal share,
        LocalDate from, LocalDate to) {
}
