package net.officefloor.hq.app.sheet;

/** The body of a request to archive a sheet: who archives it. */
public record ArchiveRequest(String user) {
}
