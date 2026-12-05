package net.officefloor.hq.app.setting;

import java.util.List;

/**
 * The sheet's settings as the screen shows them: the clerk limit ("" no limit), the roles assigned and the
 * floor (two decimals) and the terms in days (a claim's due-by is its date plus them) and the late percent
 * (two decimals) and the policy date (yyyy-mm-dd; "" when blank, the sheet's today), and the terms each grade
 * has of its own in days, by grade (a grade with none is left out: it uses the sheet's terms), and the cap
 * (two decimals; "" for none) — each of these figures the one in force on the sheet's today — and every value
 * recorded for each dated key (floor, late-pct, terms, terms-<grade>, clerk-limit, cap, proof-threshold), oldest from-date first,
 * and the proof threshold in force on the sheet's today (two decimals; "" for none), and the permission matrix as
 * set: by action, its roles comma separated (an action left blank, keeping the standing rule, is left out),
 * and the grace days ("" when off), and the delegations of the steward role, oldest first.
 */
public record SettingsResponse(String clerkLimit, List<RoleResponse> roles, String floor, String terms,
        String latePct, String policyDate, String periodNumberingFrom, java.util.Map<String, String> gradeTerms, String cap,
        java.util.Map<String, List<DatedValue>> dated, String proofThreshold,
        java.util.Map<String, String> permissions, String graceDays,
        List<DelegationResponse> delegations) {

    /** A value recorded for a dated key: in force from its from-date (yyyy-mm-dd); its value as shown ("" for none). */
    public record DatedValue(String from, String value) {
    }

    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        return new SettingsResponse(SettingsRepository.money(repository.clerkLimit(sheetId)),
                repository.roles(sheetId), SettingsRepository.money(repository.floor(sheetId)),
                String.valueOf(repository.terms(sheetId)), SettingsRepository.money(repository.latePct(sheetId)),
                policyDateText(repository.policyDateSet(sheetId)),
                policyDateText(repository.periodNumberingFrom(sheetId)), gradeTerms(sheetId, repository),
                SettingsRepository.money(repository.cap(sheetId)), dated(sheetId, repository),
                SettingsRepository.money(repository.proofThreshold(sheetId)), repository.permissions(sheetId),
                repository.graceDays(sheetId) == null ? "" : String.valueOf(repository.graceDays(sheetId)),
                repository.delegations(sheetId));
    }

    private static java.util.Map<String, String> gradeTerms(String sheetId, SettingsRepository repository) {
        java.util.Map<String, String> out = new java.util.TreeMap<>();
        repository.gradeTerms(sheetId).forEach((g, d) -> out.put(g, String.valueOf(d)));
        return out;
    }

    private static java.util.Map<String, List<DatedValue>> dated(String sheetId, SettingsRepository repository) {
        java.util.Map<String, List<DatedValue>> out = new java.util.TreeMap<>();
        repository.history(sheetId).forEach((key, values) -> out.put(key, values.stream()
                .map(d -> new DatedValue(d.from(), d.value() == null ? ""
                        : key.startsWith("terms") ? String.valueOf(d.value()) : SettingsRepository.money(d.value())))
                .toList()));
        return out;
    }

    private static String policyDateText(java.time.LocalDate date) {
        return date == null ? "" : date.toString();
    }
}
