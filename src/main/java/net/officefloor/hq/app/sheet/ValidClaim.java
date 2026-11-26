package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated claim: {@code date} is null when it is to take the sheet's today; {@code corrects} is null unless
 *  the amount is negative (a correction);
 *  {@code ref} is the external reference (trimmed), null when none was given. */
public record ValidClaim(BigDecimal amount, LocalDate date, String note, String corrects, String ref) {
}
