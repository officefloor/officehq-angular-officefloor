package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;

/** A claim's checked values; {@code date} is null when it takes the sheet's today; {@code corrects}
 *  is the number of the claim a correction corrects, null for any other claim; {@code ref} is the
 *  claim's external reference (trimmed), null when none; {@code tags} are its tags
 *  (see {@link ClaimTags#normalise}), null when none. */
public record ClaimInput(BigDecimal amount, LocalDate date, String note, String corrects, String ref, String tags) {

    /** Whether the claim is a correction: its amount is negative. */
    public boolean isCorrection() {
        return amount.signum() < 0;
    }

    /** The claim's date: the one given, else the sheet's entry date while set, else its today. */
    public LocalDate dateOn(Sheet sheet) {
        return date != null ? date : sheet.getDefaultClaimDate();
    }
}
