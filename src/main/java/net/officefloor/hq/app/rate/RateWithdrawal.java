package net.officefloor.hq.app.rate;

import java.time.LocalDate;

/** A checked request to withdraw the newest version of the grade's rate for the from-date (null: from the start). */
public record RateWithdrawal(String grade, LocalDate from) {
}
