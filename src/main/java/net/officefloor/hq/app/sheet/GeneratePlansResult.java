package net.officefloor.hq.app.sheet;

/** The answer to generating the plans' claims: the sheet after it and how many claims were made. */
public record GeneratePlansResult(Sheet sheet, int made) {
}
