package net.officefloor.hq.app.sheet;

/** Body of changing a sheet setting: its key (clerk-limit, floor, terms, terms-<grade>, late-pct, policy-date or period-numbering-from) and value (blank: no value). */
public record SettingRequest(String key, String value) {
}
