package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's policy versions, oldest first. */
public record PolicyVersionsResponse(List<PolicyVersionResponse> versions) {
}
