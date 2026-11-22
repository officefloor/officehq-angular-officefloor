package net.officefloor.hq.app.setting;

/** The sheet's settings as the screen receives them: the clerk limit ("" for no limit) the floor, the terms (days), the late percent and the policy date ("" for blank: the sheet's today) and the period numbering from-date ("" for off). */
public record SettingsResponse(String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(repository.get(sheetId, SettingsRepository.CLERK_LIMIT).orElse(""),
                repository.floor(sheetId).setScale(2).toPlainString(),
                Integer.toString(repository.terms(sheetId)),
                repository.latePct(sheetId).setScale(2).toPlainString(),
                repository.get(sheetId, SettingsRepository.POLICY_DATE).orElse(""),
                repository.get(sheetId, SettingsRepository.PERIOD_NUMBERING_FROM).orElse(""));
    }
}
