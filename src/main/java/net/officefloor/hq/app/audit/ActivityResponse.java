package net.officefloor.hq.app.audit;

import java.util.List;

/** The sheet's activity: one "<user> <EVENT> <count>" line per user and event, sorted by user then event. */
public record ActivityResponse(List<String> lines) {
}
