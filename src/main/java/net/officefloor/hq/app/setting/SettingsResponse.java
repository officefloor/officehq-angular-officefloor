package net.officefloor.hq.app.setting;

/** The sheet's settings as the screen receives them: the clerk limit ("" for no limit) the floor, the terms (days) and the late percent. */
public record SettingsResponse(String clerkLimit, String floor, String terms, String latePct) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(repository.get(sheetId, SettingsRepository.CLERK_LIMIT).orElse(""),
                repository.floor(sheetId).setScale(2).toPlainString(),
                Integer.toString(repository.terms(sheetId)),
                repository.latePct(sheetId).setScale(2).toPlainString());
    }
}
