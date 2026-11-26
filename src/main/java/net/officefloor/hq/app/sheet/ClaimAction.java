package net.officefloor.hq.app.sheet;

/** A validated change asked of a claim's status: the action and, for a reject, its (trimmed, non-blank) reason;
 *  for a void, the void reason chosen (trimmed), null when none was. */
public record ClaimAction(Kind kind, String reason) {
    public enum Kind {
        OPEN, SETTLE, VOID, APPROVE, REJECT, RESETTLE, DELETE, RESTORE, REVIEW
    }
}
