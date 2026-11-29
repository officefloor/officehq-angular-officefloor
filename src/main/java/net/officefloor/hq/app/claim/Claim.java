package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A claim made by a person on a sheet, as stored. Its number is null unless it is opened or settled.
 * Its settled due is the due fixed when it was settled; null while it is live (not settled, or
 * settled while its grade had no rate). Its opened-by is the user who opened it; null until opened.
 */
public record Claim(long id, String sheetId, long personId, BigDecimal amount, LocalDate date, String note,
        ClaimStatus status, Integer number, BigDecimal settledDue, String openedBy) {

    Claim withStatus(ClaimStatus to, Integer number) {
        return new Claim(id, sheetId, personId, amount, date, note, to, number, settledDue, openedBy);
    }

    Claim withSettledDue(BigDecimal due) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, due, openedBy);
    }

    Claim withOpenedBy(String by) {
        return new Claim(id, sheetId, personId, amount, date, note, status, number, settledDue, by);
    }
}
