package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim made by a person on a sheet, as stored. */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
        ClaimStatus status) {

    Claim withStatus(ClaimStatus to) {
        return new Claim(id, sheetId, personId, amount, date, note, to);
    }
}
