package net.officefloor.hq.app.setting;

/** A delegation of the steward role, as the screen receives it (dates yyyy-mm-dd). */
public record DelegationResponse(String delegator, String user, String from, String to) {
}
