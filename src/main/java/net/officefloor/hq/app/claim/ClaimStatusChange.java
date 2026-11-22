package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A validated change of a claim's status; a settle as of a past date carries the date ({@code on}, null: the sheet's
 * today) and the claim's due as it stood at the end of it ({@code dueOn}, null: n/a), which the settle freezes.
 */
public record ClaimStatusChange(String sheetId, String user, ClaimStatus.Action action, String reason, LocalDate on,
        BigDecimal dueOn) {
    public ClaimStatusChange(String sheetId, String user, ClaimStatus.Action action, String reason) {
        this(sheetId, user, action, reason, null, null);
    }

    public ClaimStatusChange(String sheetId, String user, ClaimStatus.Action action) {
        this(sheetId, user, action, null, null, null);
    }
}
