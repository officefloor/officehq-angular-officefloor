package net.officefloor.hq.app.setting;

/** Who delegates, the user name the steward role is delegated to, and the from- and to-dates (yyyy-mm-dd; a blank from-date is the sheet's today). */
public record DelegationRequest(String by, String user, String from, String to) {
}
