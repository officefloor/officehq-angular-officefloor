package net.officefloor.hq.app.sheet;

/** The answer to an import of people: the sheet after it, how many people were added and how many updated. */
public record ImportPeopleResult(Sheet sheet, int added, int updated) {
}
