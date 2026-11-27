package net.officefloor.hq.app.setting;

/** Who changes a setting, its key (e.g. clerk-limit) and its value (blank: unset). */
public record SettingRequest(String by, String key, String value) {
}
