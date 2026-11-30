package net.officefloor.hq.app.claim;

import java.util.List;

/**
 * A validated status change: the status it moves to, from which statuses, its audit event, and the reason
 * given for it (a reject's, or a void's chosen from the sheet's list; null for any other).
 */
public record ClaimStatusChange(String user, String to, List<String> from, String event, String reason) {

    public ClaimStatusChange(String user, String to, List<String> from, String event) {
        this(user, to, from, event, null);
    }
}
