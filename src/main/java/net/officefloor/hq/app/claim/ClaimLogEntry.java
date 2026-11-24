package net.officefloor.hq.app.claim;

/** One line of a claim's status log: the status, who set it, the sheet's today then (ISO) and the
 *  claim's due as computed at that moment (two decimals, or n/a). */
public record ClaimLogEntry(String status, String by, String on, String due) implements java.io.Serializable {
}
