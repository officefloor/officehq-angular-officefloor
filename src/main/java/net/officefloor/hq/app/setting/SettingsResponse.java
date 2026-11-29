package net.officefloor.hq.app.setting;

import java.util.List;

/** A sheet's settings: its clerk limit (null for no limit), its floor (two decimals), its terms (days), its late percent (two decimals) the roles set on it, and each grade's own terms (blank for the sheet's terms). */
public record SettingsResponse(String clerkLimit, String floor, int terms, List<RoleResponse> roles, String latePct, String policyDate,
        String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap,
        java.util.Map<String, List<SettingRepository.DatedValue>> history, String proofThreshold,
        java.util.Map<String, String> perms, String graceDays, List<DelegationResponse> delegations) {
    static SettingsResponse of(String sheetId, SettingRepository repository) {
        return new SettingsResponse(repository.setting(sheetId, SettingRepository.CLERK_LIMIT),
                repository.floor(sheetId).toPlainString(), repository.terms(sheetId), repository.roles(sheetId),
                repository.latePct(sheetId).toPlainString(), repository.policyDate(sheetId),
                repository.periodNumberingFrom(sheetId), repository.gradeTerms(sheetId),
                repository.setting(sheetId, SettingRepository.CAP), repository.history(sheetId),
                repository.setting(sheetId, SettingRepository.PROOF_THRESHOLD), repository.perms(sheetId), repository.graceDays(sheetId),
                repository.delegations(sheetId));
    }
}
