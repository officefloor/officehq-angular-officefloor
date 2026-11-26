package net.officefloor.hq.app.sheet;

/** The body of saving a sheet's settings: the clerk limit (two decimals; blank = no limit). */
public record SettingsRequest(String clerkLimit) {
}
