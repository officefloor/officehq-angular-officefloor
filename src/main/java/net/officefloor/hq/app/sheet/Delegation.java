package net.officefloor.hq.app.sheet;

/** A delegation of the steward role, as sent to the screen: {@code user} acts as a steward for {@code by} from
 *  {@code from} to {@code to} (yyyy-MM-dd, inclusive) by the sheet's today. */
public record Delegation(String user, String by, String from, String to) {
}
