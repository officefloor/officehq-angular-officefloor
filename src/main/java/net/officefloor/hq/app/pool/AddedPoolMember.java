package net.officefloor.hq.app.pool;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A member added to a pool: the pool's name, the person's name and the share (two decimals) and the
 *  membership's from- and to-dates (null when not given). */
public record AddedPoolMember(String pool, String name, BigDecimal share, LocalDate from, LocalDate to) {
}
