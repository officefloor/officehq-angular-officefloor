package net.officefloor.hq.app.period;

/** No period of that name on the sheet. */
public class PeriodNotFoundException extends Exception {

    public PeriodNotFoundException(String message) {
        super(message);
    }
}
