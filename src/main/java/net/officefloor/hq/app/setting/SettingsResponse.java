package net.officefloor.hq.app.setting;

/** The sheet's settings as the screen receives them: the clerk limit ("" for no limit). */
public record SettingsResponse(String clerkLimit) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(repository.get(sheetId, SettingsRepository.CLERK_LIMIT).orElse(""));
    }
}
