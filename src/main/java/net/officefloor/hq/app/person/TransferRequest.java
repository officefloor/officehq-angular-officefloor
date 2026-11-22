package net.officefloor.hq.app.person;

/** Request body to transfer a person to another sheet ({@code toSheetId}), and who is acting. */
public record TransferRequest(String user, String toSheetId) {
}
