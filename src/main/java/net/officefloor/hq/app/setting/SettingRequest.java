package net.officefloor.hq.app.setting;

/**
 * Who changes a setting, its key (e.g. clerk-limit), its value (blank: unset) and, for a dated
 * setting, the from-date it is in force from (yyyy-mm-dd; blank: the sheet's today).
 */
public record SettingRequest(String by, String key, String value, String from) {
}
