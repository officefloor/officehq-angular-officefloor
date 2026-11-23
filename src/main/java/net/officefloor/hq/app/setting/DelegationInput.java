package net.officefloor.hq.app.setting;

/** A bound delegation: the trimmed user name and the dates as typed ("" when blank). */
public record DelegationInput(String user, String from, String to) {
}
