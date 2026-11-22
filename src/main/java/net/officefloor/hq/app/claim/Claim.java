package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim as stored: made by a person on a sheet. */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note, ClaimStatus status,
        Long number) {
}
