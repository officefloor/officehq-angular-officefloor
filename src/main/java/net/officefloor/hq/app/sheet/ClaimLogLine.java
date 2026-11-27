package net.officefloor.hq.app.sheet;

/**
 * A line of a claim's status log: the status it was given, the user who gave it (null when unnamed), the
 * sheet's today then (yyyy-mm-dd) and the claim's due as computed then (null when it had none).
 */
public record ClaimLogLine(String status, String by, String on, String due) {
}
