package net.officefloor.hq.app.person;

import java.time.LocalDate;

/** A grade a person holds from its from-date on; null for the beginning of time (the grade first given). */
public record PersonGrade(String grade, LocalDate from) {
}
