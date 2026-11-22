package net.officefloor.hq.app.setting;

/**
 * Request body to change the sheet's settings: who is acting, the clerk limit (blank: no limit), the
 * floor and the terms (whole days). A setting left out (null) is not changed.
 */
public record SettingsRequest(String user, String clerkLimit, String floor, String terms, String latePct) {
}
