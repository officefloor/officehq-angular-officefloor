package net.officefloor.hq.app.sheet;

import java.util.List;

/** The audit lines of a sheet as the audit file holds them, newest first. */
public record AuditView(List<String> lines) {
}
