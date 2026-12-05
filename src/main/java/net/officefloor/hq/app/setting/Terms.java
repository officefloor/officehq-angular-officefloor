package net.officefloor.hq.app.setting;

/** Terms once read and checked, in days: a new claim of a grade without terms of its own is due by its date plus them. */
public record Terms(int days) {
}
