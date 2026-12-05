package net.officefloor.hq.app.pool;

import java.time.LocalDate;

/**
 * A pool member that has been read and checked: a person (personId, memberPool null) or another pool (memberPool,
 * personId 0), with the share in hundredths of a percent, 1..10000, and the membership's optional from and to dates
 * (null: open; the to not before the from).
 */
public record ValidPoolMember(String pool, long personId, String memberPool, int shareCents, LocalDate from,
        LocalDate to) {
}
