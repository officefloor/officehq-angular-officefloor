package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.SheetResponse;

/** The answer to an import of people: the sheet as it is now and how many people were added and updated. */
public record ImportPeopleResponse(SheetResponse sheet, int added, int updated) {
}
