package net.officefloor.hq.app.setting;

/** Body of a save of the sheet's settings: the signed-in user and the clerk limit (blank for none). */
public record SettingsRequest(String user, String clerkLimit) {
}
