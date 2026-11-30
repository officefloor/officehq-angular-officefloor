package net.officefloor.hq.app.claim;

import java.util.List;

/**
 * A validated status change: the status it moves to, from which statuses, its audit event, and the reason
 * given for it (a reject's, or a void's chosen from the sheet's list; null for any other), and the key of
 * the bulk settle a settle belongs to (null: settled one at a time, or not a settle).
 */
public record ClaimStatusChange(String user, String to, List<String> from, String event, String reason, String batch) {

    public ClaimStatusChange(String user, String to, List<String> from, String event, String reason) {
        this(user, to, from, event, reason, null);
    }

    public ClaimStatusChange(String user, String to, List<String> from, String event) {
        this(user, to, from, event, null);
    }
}
