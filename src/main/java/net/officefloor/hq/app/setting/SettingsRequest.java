package net.officefloor.hq.app.setting;

/** Request body to change the sheet's settings: who is acting and the clerk limit (blank: no limit). */
public record SettingsRequest(String user, String clerkLimit) {
}
