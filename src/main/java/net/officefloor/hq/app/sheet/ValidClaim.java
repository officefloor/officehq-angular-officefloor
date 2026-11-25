package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A validated claim: {@code date} is null when it is to take the sheet's today. */
public record ValidClaim(BigDecimal amount, LocalDate date, String note) {
}
