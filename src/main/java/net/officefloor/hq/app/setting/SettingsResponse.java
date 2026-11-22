package net.officefloor.hq.app.setting;

/** The sheet's settings as the screen receives them: the clerk limit ("" for no limit) and the floor. */
public record SettingsResponse(String clerkLimit, String floor) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(repository.get(sheetId, SettingsRepository.CLERK_LIMIT).orElse(""),
                repository.floor(sheetId).setScale(2).toPlainString());
    }
}
