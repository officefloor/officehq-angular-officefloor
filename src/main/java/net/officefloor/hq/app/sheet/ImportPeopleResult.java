package net.officefloor.hq.app.sheet;

/** The answer to an import of people: the sheet after it and how many people were added. */
public record ImportPeopleResult(Sheet sheet, int added) {
}
