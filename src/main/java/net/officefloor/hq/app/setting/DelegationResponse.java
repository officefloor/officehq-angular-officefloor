package net.officefloor.hq.app.setting;

/** A delegation of the steward role: the user, the from- and to-date (yyyy-mm-dd, inclusive) and the steward who delegated. */
public record DelegationResponse(String user, String from, String to, String by) implements java.io.Serializable {
}
