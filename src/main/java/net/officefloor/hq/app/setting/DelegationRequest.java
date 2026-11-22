package net.officefloor.hq.app.setting;

/** Request body to delegate the steward role: who is acting, the user name it is for and the from/to dates (yyyy-mm-dd). */
public record DelegationRequest(String user, String name, String from, String to) {
}
