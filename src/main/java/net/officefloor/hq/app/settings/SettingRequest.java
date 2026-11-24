package net.officefloor.hq.app.settings;

/** The body of a setting change: the setting's key, its value (blank: none), who makes the change,
 *  and for a dated setting the date it is in force from (blank: the sheet's today). */
public record SettingRequest(String key, String value, String user, String from) {
}
