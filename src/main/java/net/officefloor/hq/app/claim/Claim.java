package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A claim made by a person on a sheet, as stored. Its number is null unless it is opened or settled. */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
        ClaimStatus status, Integer number) {

    Claim withStatus(ClaimStatus to, Integer number) {
        return new Claim(id, sheetId, personId, amount, date, note, to, number);
    }
}
