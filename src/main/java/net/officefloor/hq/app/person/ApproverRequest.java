package net.officefloor.hq.app.person;

import jakarta.validation.constraints.NotBlank;

/** Body of setting a person's approver: the signed-in user and the approver's user name (blank: none). */
public record ApproverRequest(@NotBlank String user, String approver) {
}
