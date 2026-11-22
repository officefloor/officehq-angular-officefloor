package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A grade a person holds from a date; {@code from} null: from the beginning of time. */
public record GradeFrom(String grade, LocalDate from) {
}
