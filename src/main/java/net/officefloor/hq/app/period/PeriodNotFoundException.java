package net.officefloor.hq.app.period;

/** No such period on the sheet. */
public class PeriodNotFoundException extends Exception {
    public PeriodNotFoundException(String message) {
        super(message);
    }
}
