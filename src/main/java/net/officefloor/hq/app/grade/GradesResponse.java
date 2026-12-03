package net.officefloor.hq.app.grade;

import java.util.List;

/** The grades of a sheet, A first. */
public record GradesResponse(List<GradeResponse> grades) {
}
