package net.officefloor.hq.app.period;

/** Request body to roll a fiscal year over: who is acting, and the fiscal year (yyyy) being closed out. */
public record RolloverRequest(String user, String year) {
}
