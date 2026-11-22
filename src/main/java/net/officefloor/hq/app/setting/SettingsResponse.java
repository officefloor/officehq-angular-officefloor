package net.officefloor.hq.app.setting;

import java.util.LinkedHashMap;
import java.util.Map;

/** The sheet's settings as the screen receives them: the clerk limit ("" for no limit) the floor, the terms (days), the late percent and the policy date ("" for blank: the sheet's today) and the period numbering from-date ("" for off), each grade's own terms ("" for the sheet's terms), and the cap ("" for no cap). */
public record SettingsResponse(String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom,
        Map<String, String> gradeTerms, String cap) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(repository.get(sheetId, SettingsRepository.CLERK_LIMIT).orElse(""),
                repository.floor(sheetId).setScale(2).toPlainString(),
                Integer.toString(repository.terms(sheetId)),
                repository.latePct(sheetId).setScale(2).toPlainString(),
                repository.get(sheetId, SettingsRepository.POLICY_DATE).orElse(""),
                repository.get(sheetId, SettingsRepository.PERIOD_NUMBERING_FROM).orElse(""),
                gradeTerms(sheetId, repository),
                repository.get(sheetId, SettingsRepository.CAP).orElse(""));
    }

    /** Each grade's own terms ("" when it uses the sheet's terms). */
    private static Map<String, String> gradeTerms(String sheetId, SettingsRepository repository) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String g : SettingsRepository.GRADES) {
            m.put(g, repository.get(sheetId, SettingsRepository.termsKey(g)).orElse(""));
        }
        return m;
    }
}
