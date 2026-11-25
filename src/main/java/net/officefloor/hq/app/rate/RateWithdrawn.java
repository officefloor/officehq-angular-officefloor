package net.officefloor.hq.app.rate;

/** The result of a withdrawal: the grade and from-date withdrawn and the version that applies again
 *  (null when the rate is gone). */
public record RateWithdrawn(String grade, String from, Rate restored) implements java.io.Serializable {
}
