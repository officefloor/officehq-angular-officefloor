package net.officefloor.hq.app.setting;

/** Body of saving the sheet's settings: each setting given is saved, one left out (null) is kept.
 *  clerkLimit: up to two decimals, blank for no limit; floor: up to two decimals, blank for the
 *  default (1.00). A body giving neither saves the clerk limit as no limit. */
public record SettingsRequest(String clerkLimit, String floor) {
}
