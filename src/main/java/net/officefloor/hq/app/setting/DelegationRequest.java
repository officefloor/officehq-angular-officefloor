package net.officefloor.hq.app.setting;

/** Body of delegating the steward role: the user, from-date and to-date (yyyy-MM-dd; a blank
 *  from-date is the sheet's today, a blank to-date the from-date). */
public record DelegationRequest(String user, String from, String to) {
}
