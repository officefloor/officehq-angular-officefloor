package net.officefloor.hq.app.settings;

/** A policy version: its number, from-date (yyyy-mm-dd; null: none), the setting changed, its value and its claim count. */
public record PolicyVersionResponse(int version, String from, String key, String value, int claims) {
}
