package net.officefloor.hq.app.statement;

/** A person's statements as the screen shows them: how many were taken, and the last one's
 *  due-total (two decimals or n/a) and date (yyyy-mm-dd); both null when none was taken. */
public record StatementSummary(long personId, long count, String dueTotal, String date) implements java.io.Serializable {
}
