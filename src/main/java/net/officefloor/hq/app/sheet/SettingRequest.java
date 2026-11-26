package net.officefloor.hq.app.sheet;

/** Body of changing a sheet setting: its key (clerk-limit, floor, terms, terms-<grade>, grace-<grade>, proof-threshold-<grade>, late-pct, policy-date, entry-date, period-numbering-from, cap, proof-threshold, note-threshold or perm-<action>) and value (blank: no value); {@code from} is the date a dated setting's value applies from (blank or absent: the
 *  sheet's today), never given for policy-date, entry-date or period-numbering-from. */
public record SettingRequest(String key, String value, String from) {
}
