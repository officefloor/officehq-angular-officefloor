package net.officefloor.hq.app;

/** Adds a field to the end of an audit record, from its event, sheet id and user (by=). */
public interface AuditAttribution {

    /** The field (name=value) to end the record with, or null for none. */
    String suffix(String event, String sheetId, String user);
}
