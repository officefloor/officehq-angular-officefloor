package net.officefloor.hq.app.grade;

import java.util.List;

/** The sheet's grades (built-in first, then those added) and which are retired. */
public record GradesResponse(List<String> grades, List<String> retired) {
}
