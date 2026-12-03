package net.officefloor.hq.app.settings;

/** Body of saving the sheet's settings: the clerk limit (blank: no limit). */
public record SettingsRequest(String clerkLimit) {
}
