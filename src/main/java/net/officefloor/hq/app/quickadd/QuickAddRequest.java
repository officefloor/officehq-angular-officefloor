package net.officefloor.hq.app.quickadd;

import jakarta.validation.constraints.NotBlank;

/** Body of a quick-add: the signed-in user, the person's name and the claim's amount. */
public record QuickAddRequest(@NotBlank String user, String name, String amount) {
}
