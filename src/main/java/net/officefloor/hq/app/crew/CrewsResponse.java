package net.officefloor.hq.app.crew;

import java.util.List;

/** The sheet's crews, in the order they were added. */
public record CrewsResponse(List<CrewResponse> crews) {
}
