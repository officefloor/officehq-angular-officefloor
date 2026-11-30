package net.officefloor.hq.app.claim;

import java.util.List;

/** A validated status change: the status it moves to, from which statuses, and its audit event. */
public record ClaimStatusChange(String user, String to, List<String> from, String event) {
}
