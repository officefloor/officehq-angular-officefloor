package net.officefloor.hq.app.sheet;

import java.util.List;

/**
 * A loaded sheet, as sent to the screen. {@code today} is the sheet's own date (yyyy-MM-dd);
 * {@code people} are listed in the order they were added; {@code claimedTotal} is everyone's
 * claimed added up, with two decimals.
 */
public record Sheet(String id, String today, List<Person> people, String claimedTotal) {
}
