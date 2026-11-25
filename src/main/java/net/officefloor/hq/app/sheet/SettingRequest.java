package net.officefloor.hq.app.sheet;

/** Body of changing a sheet setting: its key (clerk-limit, floor or terms) and value (blank: no value). */
public record SettingRequest(String key, String value) {
}
