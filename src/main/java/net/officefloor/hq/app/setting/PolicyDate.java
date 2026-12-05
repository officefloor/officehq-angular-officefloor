package net.officefloor.hq.app.setting;

import java.time.LocalDate;

/** A policy date once read and checked; null for blank (the sheet's today). */
public record PolicyDate(LocalDate date) {
}
