package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;

/** A claim's checked values; {@code date} is null when it takes the sheet's today. */
public record ClaimInput(BigDecimal amount, LocalDate date, String note) {

    /** The claim's date: the one given, else the sheet's today. */
    public LocalDate dateOn(Sheet sheet) {
        return date != null ? date : sheet.getToday();
    }
}
