package net.officefloor.hq.app.sheet;

/**
 * The body of saving a sheet's settings: the clerk limit (two decimals; blank = no limit) and the floor (two
 * decimals) and the terms (whole days). A setting left out (null) is not changed.
 */
public record SettingsRequest(String clerkLimit, String floor, String terms) {
}
