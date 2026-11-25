package net.officefloor.hq.app.settings;

/** A policy version: its number (from 1 per sheet, in the order made), the date it is in force from
 *  (yyyy-mm-dd; null for none, in force on every date), the policy setting it changed and the value it set it to. */
public record PolicyVersion(int version, String from, String key, String value) implements java.io.Serializable {
}
