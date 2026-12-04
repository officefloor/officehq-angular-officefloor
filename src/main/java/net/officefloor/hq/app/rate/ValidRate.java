package net.officefloor.hq.app.rate;

/** A rate once read and checked: the grade and its percent in hundredths of a percent. */
public record ValidRate(String grade, long basisPoints) {
}
