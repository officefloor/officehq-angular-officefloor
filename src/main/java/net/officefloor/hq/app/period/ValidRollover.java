package net.officefloor.hq.app.period;

/** A rollover request whose fields passed validation: who rolls over, and the old fiscal year (yyyy). */
public record ValidRollover(String user, int year) {
}
