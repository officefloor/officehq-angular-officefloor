package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A loaded sheet, as sent to the screen. {@code today} is the sheet's own date (yyyy-MM-dd);
 * {@code people} are listed in the order they were added; {@code claimedTotal} is everyone's
 * claimed added up, with two decimals; {@code rates} are the grades' rates in force on the sheet's
 * today (grade order; a grade with none is left out); {@code dueTotal} is everyone's due-total added up,
 * skipping n/a, with two decimals; {@code rateHistory} is every rate set on the sheet, by grade then from-date
 * (a rate with no from-date first); {@code periods} are the sheet's periods in from-date order, each with its due-total.
 */
public record Sheet(String id, String today, List<Person> people, String claimedTotal, List<Rate> rates,
        String dueTotal, List<Rate> rateHistory, List<Period> periods) {
}
