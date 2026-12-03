package net.officefloor.hq.app.sheet;

/** Body of PUT /api/sheets/{sheetId}/today: the new today as yyyy-mm-dd. */
public record TodayRequest(String today) {
}
