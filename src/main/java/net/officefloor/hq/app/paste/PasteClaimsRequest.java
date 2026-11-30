package net.officefloor.hq.app.paste;

import jakarta.validation.constraints.NotBlank;

/** Body of a paste of claims: the signed-in user and the pasted text, one claim per line. */
public record PasteClaimsRequest(@NotBlank String user, String text) {
}
