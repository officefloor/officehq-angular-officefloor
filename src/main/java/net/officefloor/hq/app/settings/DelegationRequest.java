package net.officefloor.hq.app.settings;

/** The body of a delegation: the user name given the steward role, its from-date and to-date
 *  (yyyy-mm-dd, inclusive; a blank from-date is the sheet's today), and who delegates. */
public record DelegationRequest(String name, String from, String to, String user) {
}
