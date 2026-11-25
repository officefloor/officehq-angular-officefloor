package net.officefloor.hq.app.sheet;

/** Body of changing a sheet setting: its key (clerk-limit, floor, terms, terms-<grade>, late-pct, policy-date, period-numbering-from or cap) and value (blank: no value). */
public record SettingRequest(String key, String value) {
}
