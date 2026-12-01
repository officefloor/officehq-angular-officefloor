package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of flagging a person: the signed-in user, the reason, and the until-date (yyyy-mm-dd; blank: the sheet's today). */
public record FlagRequest(@NotBlank String user, String reason, String until) {
}
