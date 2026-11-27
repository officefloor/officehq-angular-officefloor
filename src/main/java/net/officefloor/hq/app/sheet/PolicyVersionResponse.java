package net.officefloor.hq.app.sheet;

/**
 * One policy version: its number, its from-date (null = in force from the start), the policy setting its change set
 * and the value it set (null = cleared), and how many of the sheet's claims fall under it, and the due of those
 * of them that count toward the live totals, added up (two decimals).
 */
public record PolicyVersionResponse(int version, String from, String key, String value, int claims, String dueTotal) {
}
