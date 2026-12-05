package net.officefloor.hq.app.rate;

import java.time.LocalDate;

/** A rate once read and checked: the grade, its percent in hundredths of a percent and its from-date (null: from the start) and its to-date (null: no end). */
public record ValidRate(String grade, long basisPoints, LocalDate from, LocalDate to) {
}
