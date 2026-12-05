package net.officefloor.hq.app.setting;

/** The body of changing a setting: its new value (blank: none), and for a dated setting the from-date it is in force from (blank: the sheet's today). */
public record SettingRequest(String value, String from) {
}
