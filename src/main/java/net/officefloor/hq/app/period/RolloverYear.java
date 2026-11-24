package net.officefloor.hq.app.period;

/** The fiscal year being rolled over, FY&lt;year&gt; (the generate makes the next one's periods). */
public record RolloverYear(int year) {

    public String name() {
        return "FY" + year;
    }
}
