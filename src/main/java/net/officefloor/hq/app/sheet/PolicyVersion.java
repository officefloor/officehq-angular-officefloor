package net.officefloor.hq.app.sheet;

/** One policy version: its number, the from-date it applies from (or start), the setting it changed and its value
 *  (blank: none), and how many claims of the sheet it is the policy version of, and the due of
 *  those of them that count, added up (two decimals). */
public record PolicyVersion(int version, String from, String key, String value, int claims, String dueTotal) {
}
