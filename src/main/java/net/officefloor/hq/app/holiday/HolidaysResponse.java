package net.officefloor.hq.app.holiday;

import java.util.List;

/** The sheet's holidays (yyyy-mm-dd), earliest first. */
public record HolidaysResponse(List<String> holidays) {
}
