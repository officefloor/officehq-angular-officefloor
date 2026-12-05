package net.officefloor.hq.app.setting;

import java.util.List;

/**
 * The sheet's settings as the screen shows them: the clerk limit ("" no limit), the roles assigned and the
 * floor (two decimals) and the terms in days (a claim's due-by is its date plus them) and the late percent
 * (two decimals) and the policy date (yyyy-mm-dd; "" when blank, the sheet's today), and the terms each grade
 * has of its own in days, by grade (a grade with none is left out: it uses the sheet's terms), and the cap
 * (two decimals; "" for none).
 */
public record SettingsResponse(String clerkLimit, List<RoleResponse> roles, String floor, String terms,
        String latePct, String policyDate, String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap) {
    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(SettingsRepository.money(repository.clerkLimit(sheetId)),
                repository.roles(sheetId), SettingsRepository.money(repository.floor(sheetId)),
                String.valueOf(repository.terms(sheetId)), SettingsRepository.money(repository.latePct(sheetId)),
                policyDateText(repository.policyDateSet(sheetId)),
                policyDateText(repository.periodNumberingFrom(sheetId)), gradeTerms(sheetId, repository),
                SettingsRepository.money(repository.cap(sheetId)));
    }

    private static java.util.Map<String, String> gradeTerms(String sheetId, SettingsRepository repository) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        repository.gradeTerms(sheetId).forEach((g, d) -> out.put(g, String.valueOf(d)));
        return out;
    }

    private static String policyDateText(java.time.LocalDate date) {
        return date == null ? "" : date.toString();
    }
}
