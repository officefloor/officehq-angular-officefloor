package net.officefloor.hq.app.period;

import jakarta.validation.constraints.NotBlank;

/** Body of a paste of opening balances: the signed-in user and the pasted text, one name,period,amount per line. */
public record OpeningImportRequest(@NotBlank String user, String text) {
}
