package net.officefloor.hq.app.sheet;

/** The sheet after an import of people, with how many people were added. */
public record ImportPeopleResponse(SheetResponse sheet, int added, int updated) {
}
