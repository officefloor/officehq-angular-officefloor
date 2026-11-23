package net.officefloor.hq.app.rate;

import java.time.LocalDate;

/** A validated withdrawal, by a steward, of the newest version of a grade's rate for a from-date (null: none). */
public record RateWithdrawal(String sheetId, String user, String grade, LocalDate from) {
}
