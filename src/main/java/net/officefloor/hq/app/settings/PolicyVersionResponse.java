package net.officefloor.hq.app.settings;

/**
 * A policy version: its number, from-date (yyyy-mm-dd; null: none), the setting changed, its value, its claim count
 * and the due of those of its claims that count, added up (two decimals).
 */
public record PolicyVersionResponse(int version, String from, String key, String value, int claims, String dueTotal) {

    public PolicyVersionResponse(int version, String from, String key, String value, int claims) {
        this(version, from, key, value, claims, "0.00");
    }
}
