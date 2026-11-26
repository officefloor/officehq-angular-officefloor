package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim as stored, with the name of its person its number (null when it has none) and who opened it (null when
 * not recorded). */
public record StoredClaim(String person, BigDecimal amount, LocalDate date, ClaimStatus status, String number, String openedBy,
        LocalDate dueBy) {
}
