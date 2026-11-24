package net.officefloor.hq.app.settings;

/** The body of a setting change: the setting's key, its value (blank: none) and who makes the change. */
public record SettingRequest(String key, String value, String user) {
}
