package net.officefloor.hq.app.person;

import java.util.List;

/** The sheet's people in list order after a person moved. */
public record MovedResponse(List<PersonResponse> people) {
}
