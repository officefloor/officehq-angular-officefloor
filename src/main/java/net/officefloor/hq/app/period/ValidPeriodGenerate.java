package net.officefloor.hq.app.period;

/** A generate request whose fields passed validation: who generates, and the from and to dates as typed (trimmed; blank is the sheet's today), and the fiscal year as typed (trimmed; null: not by fiscal year). */
public record ValidPeriodGenerate(String user, String from, String to, String fiscalYear) {
}
