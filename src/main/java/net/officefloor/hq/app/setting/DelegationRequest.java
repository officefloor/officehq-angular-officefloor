package net.officefloor.hq.app.setting;

/** Body of a delegation of the steward role: the signed-in steward, the user delegated to and the from- and to-date (yyyy-mm-dd). */
public record DelegationRequest(String user, String delegate, String from, String to) {
}
