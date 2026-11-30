package net.officefloor.hq.app.person;

import java.util.List;

/** The result of a bulk hold: how many people were held, and those people as stored now. */
public record BulkHeld(int held, List<PersonResponse> people) {
}
