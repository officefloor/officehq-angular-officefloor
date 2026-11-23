package net.officefloor.hq.app.setting;

/** Body of saving the sheet's settings: the clerk limit (up to two decimals; blank: no limit). */
public record SettingsRequest(String clerkLimit) {
}
