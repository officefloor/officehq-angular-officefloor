package net.officefloor.hq.app.setting;

/**
 * A policy version as shown: its number, its from-date (or "start" when it has none), the setting it changed, the
 * value it set, how many of the sheet's claims have it as their policy version, and the due (money) of those of them that count, added up.
 */
public record PolicyVersionResponse(int version, String from, String key, String value, int claims, String dueTotal) {
}
