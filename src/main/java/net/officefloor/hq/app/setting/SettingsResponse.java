package net.officefloor.hq.app.setting;

import java.util.List;

/** A sheet's settings: its clerk limit (null for no limit), its floor (two decimals), its terms (days), its late percent (two decimals) the roles set on it, and each grade's own terms (blank for the sheet's terms); policyFroms is each policy version's from-date in version order (null: counts always); policyVersions is each policy version, oldest first. */
public record SettingsResponse(String clerkLimit, String floor, int terms, List<RoleResponse> roles, String latePct, String policyDate,
        String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap,
        java.util.Map<String, List<SettingRepository.DatedValue>> history, String proofThreshold,
        java.util.Map<String, String> perms, String graceDays, List<DelegationResponse> delegations,
        String noteThreshold, String entryDate, String pot, String parent, int fiscalStartMonth,
        String alertThreshold, String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla,
        List<String> policyFroms, List<SettingRepository.PolicyVersion> policyVersions) {
    static SettingsResponse of(String sheetId, SettingRepository repository) {
        return new SettingsResponse(repository.setting(sheetId, SettingRepository.CLERK_LIMIT),
                repository.floor(sheetId).toPlainString(), repository.terms(sheetId), repository.roles(sheetId),
                repository.latePct(sheetId).toPlainString(), repository.policyDate(sheetId),
                repository.periodNumberingFrom(sheetId), repository.gradeTerms(sheetId),
                repository.setting(sheetId, SettingRepository.CAP), repository.history(sheetId),
                repository.setting(sheetId, SettingRepository.PROOF_THRESHOLD), repository.perms(sheetId), repository.graceDays(sheetId),
                repository.delegations(sheetId), repository.setting(sheetId, SettingRepository.NOTE_THRESHOLD),
                repository.entryDate(sheetId), nonNull(repository.setting(sheetId, SettingRepository.POT)),
                repository.parent(sheetId), repository.fiscalStartMonth(sheetId),
                nonNull(repository.setting(sheetId, SettingRepository.ALERT_THRESHOLD)),
                repository.escalateAfter(sheetId), repository.reviewSla(sheetId), repository.proofKindsText(sheetId),
                nonNull(repository.setting(sheetId, SettingRepository.DEFAULT_GRADE)),
                nonNull(repository.setting(sheetId, SettingRepository.SCORE_MID)),
                nonNull(repository.setting(sheetId, SettingRepository.SCORE_HIGH)),
                nonNull(repository.setting(sheetId, SettingRepository.SCORE_LOG)),
                nonNull(repository.setting(sheetId, SettingRepository.MAX_OPEN)), repository.pendingSla(sheetId),
                repository.policyFroms(sheetId, null), repository.policyVersions(sheetId, null));
    }

    /** The sheet's settings as they stood at the end of the date, the date standing in for the sheet's today. */
    static SettingsResponse asOf(String sheetId, SettingRepository repository, java.time.LocalDate date) {
        java.util.function.Function<String, String> v = key -> repository.settingAsOfDate(sheetId, key, date);
        java.util.function.BiFunction<String, String, String> or = (key, dflt) -> {
            String x = v.apply(key);
            return x == null || x.isEmpty() ? dflt : x;
        };
        java.util.Map<String, String> gradeTerms = new java.util.LinkedHashMap<>();
        for (String g : SettingRepository.GRADES) gradeTerms.put(g, or.apply(SettingRepository.gradeTermsKey(g), ""));
        java.util.Map<String, String> perms = new java.util.LinkedHashMap<>();
        for (String a : SettingRepository.PERM_ACTIONS) perms.put(SettingRepository.permKey(a), or.apply(SettingRepository.permKey(a), ""));
        return new SettingsResponse(v.apply(SettingRepository.CLERK_LIMIT),
                new java.math.BigDecimal(or.apply(SettingRepository.FLOOR, SettingRepository.DEFAULT_FLOOR)).setScale(2).toPlainString(),
                Integer.parseInt(or.apply(SettingRepository.TERMS, SettingRepository.DEFAULT_TERMS)),
                repository.rolesAsOf(sheetId, date),
                new java.math.BigDecimal(or.apply(SettingRepository.LATE_PCT, SettingRepository.DEFAULT_LATE_PCT)).setScale(2).toPlainString(),
                or.apply(SettingRepository.POLICY_DATE, ""), or.apply(SettingRepository.PERIOD_NUMBERING_FROM, ""), gradeTerms,
                v.apply(SettingRepository.CAP), repository.historyAsOf(sheetId, date), v.apply(SettingRepository.PROOF_THRESHOLD),
                perms, or.apply(SettingRepository.GRACE_DAYS, ""), repository.delegationsAsOf(sheetId, date),
                v.apply(SettingRepository.NOTE_THRESHOLD), or.apply(SettingRepository.ENTRY_DATE, ""),
                or.apply(SettingRepository.POT, ""), repository.parent(sheetId), repository.fiscalStartMonth(sheetId),
                or.apply(SettingRepository.ALERT_THRESHOLD, ""), or.apply(SettingRepository.ESCALATE_AFTER, ""),
                or.apply(SettingRepository.REVIEW_SLA, ""), or.apply(SettingRepository.PROOF_KINDS, ""),
                or.apply(SettingRepository.DEFAULT_GRADE, ""), or.apply(SettingRepository.SCORE_MID, ""),
                or.apply(SettingRepository.SCORE_HIGH, ""), or.apply(SettingRepository.SCORE_LOG, ""),
                or.apply(SettingRepository.MAX_OPEN, ""), or.apply(SettingRepository.PENDING_SLA, ""),
                repository.policyFroms(sheetId, date), repository.policyVersions(sheetId, date));
    }

    private static String nonNull(String v) {
        return v == null ? "" : v;
    }
}
