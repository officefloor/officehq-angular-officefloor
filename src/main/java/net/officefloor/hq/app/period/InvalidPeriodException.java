package net.officefloor.hq.app.period;

/** The period is refused: a blank name, a name already used on the sheet, a date that is not a real
 *  date, a from-date after its to-date, or dates overlapping another period of the sheet. */
public class InvalidPeriodException extends Exception {

    public InvalidPeriodException(String message) {
        super(message);
    }
}
