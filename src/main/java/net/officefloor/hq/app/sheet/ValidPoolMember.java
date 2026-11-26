package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A validated pool member: the pool's name, either the person's id (memberPool null) or the member pool's name
 * (personId null), a share of 0.01 to 100.00 (two decimals), and the membership's from- and to-dates (each null when
 * not given; to never before from).
 */
public record ValidPoolMember(String pool, Long personId, String memberPool, BigDecimal share, LocalDate from,
        LocalDate to) {
}
