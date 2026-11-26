package net.officefloor.hq.app.sheet;

import java.time.LocalDate;

/** A validated change asked of a claim's status: the action and, for a reject, its (trimmed, non-blank) reason;
 *  for a void, the void reason chosen (trimmed), null when none was; for a settle, the date it is settled as of
 *  ({@code on}, null: as it stands now) and the claim's due as it stood at the end of that day ({@code onDue},
 *  filled in once worked out). */
public record ClaimAction(Kind kind, String reason, LocalDate on, String onDue) {
    public enum Kind {
        OPEN, SETTLE, VOID, APPROVE, REJECT, RESETTLE, DELETE, RESTORE, REVIEW
    }

    public ClaimAction(Kind kind, String reason) {
        this(kind, reason, null, null);
    }
}
