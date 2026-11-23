package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;

/**
 * The sheet's settings as the screen receives them, each the value in force on the sheet's today: the
 * clerk limit ("" for no limit), the floor, the terms (days), the late percent, the policy date ("" for
 * blank: the sheet's today) and the period numbering from-date ("" for off), each grade's own terms
 * ("" for the sheet's terms), and the cap ("" for no cap), and the proof threshold ("" for none), and the grace days ("" for off), and the note threshold ("" for none), and the entry date ("" for off). With every dated setting's recorded values,
 * by key, oldest from-date first. And each grade's grace days ("" for none), and each grade's proof threshold ("" for none). And the pot ("" for none). And the parent sheet id ("" for none). And the fiscal year start month (1 to 12). And the alert threshold ("" for off). And the proof kinds ("" for none). And the default grade ("" for blank: A). And each grade's clerk limit ("" for none). And the score thresholds, mid and high ("" for none). And the score log switch ("on", "" for off). And the most open claims per person ("" for none). And the from-date of each policy version, in version order
 * ("" for none: it counts on every date).
 */
public record SettingsResponse(String clerkLimit, String floor, String terms, String latePct, String policyDate, String periodNumberingFrom,
        Map<String, String> gradeTerms, String cap, Map<String, List<DatedValue>> history, String proofThreshold,
        Map<String, String> perms, String graceDays, String noteThreshold, String entryDate,
        Map<String, String> gradeGrace, Map<String, String> gradeProof, String pot, String parent, String fiscalStartMonth, String alertThreshold, String rounding, String reviewThreshold, String escalateAfter, String reviewSla, String proofKinds, String defaultGrade,
        Map<String, String> gradeClerk, String scoreMid, String scoreHigh, String scoreLog, String maxOpen, String pendingSla,
        List<String> policyVersions) {

    /** A dated setting's value from a from-date ("" for blank). */
    public record DatedValue(String from, String value) {
    }

    public static SettingsResponse of(String sheetId, SettingsRepository repository) {
        LocalDate today = repository.today(sheetId);
        Map<String, NavigableMap<LocalDate, String>> h = repository.histories(sheetId);
        Map<String, String> gradeTerms = new LinkedHashMap<>();
        for (String g : SettingsRepository.GRADES) {
            gradeTerms.put(g, SettingsRepository.on(h.get(SettingsRepository.termsKey(g)), today).orElse(""));
        }
        Map<String, String> gradeGrace = new LinkedHashMap<>();
        for (String g : SettingsRepository.GRADES) {
            gradeGrace.put(g, SettingsRepository.on(h.get(SettingsRepository.graceKey(g)), today).orElse(""));
        }
        Map<String, String> gradeProof = new LinkedHashMap<>();
        for (String g : SettingsRepository.GRADES) {
            gradeProof.put(g, SettingsRepository.on(h.get(SettingsRepository.proofKey(g)), today).orElse(""));
        }
        Map<String, String> gradeClerk = new LinkedHashMap<>();
        for (String g : SettingsRepository.GRADES) {
            gradeClerk.put(g, SettingsRepository.on(h.get(SettingsRepository.clerkKey(g)), today).orElse(""));
        }
        Map<String, List<DatedValue>> history = new LinkedHashMap<>();
        for (Map.Entry<String, NavigableMap<LocalDate, String>> e : h.entrySet()) {
            List<DatedValue> list = new ArrayList<>();
            e.getValue().forEach((from, value) -> list.add(new DatedValue(from.toString(), value)));
            history.put(e.getKey(), list);
        }
        return new SettingsResponse(
                SettingsRepository.on(h.get(SettingsRepository.CLERK_LIMIT), today).orElse(""),
                SettingsRepository.on(h.get(SettingsRepository.FLOOR), today).orElse(SettingsRepository.DEFAULT_FLOOR),
                SettingsRepository.on(h.get(SettingsRepository.TERMS), today)
                        .orElse(Integer.toString(SettingsRepository.DEFAULT_TERMS)),
                SettingsRepository.on(h.get(SettingsRepository.LATE_PCT), today).orElse(SettingsRepository.DEFAULT_LATE_PCT),
                repository.get(sheetId, SettingsRepository.POLICY_DATE).orElse(""),
                repository.get(sheetId, SettingsRepository.PERIOD_NUMBERING_FROM).orElse(""),
                gradeTerms,
                SettingsRepository.on(h.get(SettingsRepository.CAP), today).orElse(""),
                history,
                SettingsRepository.on(h.get(SettingsRepository.PROOF_THRESHOLD), today).orElse(""),
                repository.perms(sheetId),
                repository.get(sheetId, SettingsRepository.GRACE_DAYS).orElse(""),
                SettingsRepository.on(h.get(SettingsRepository.NOTE_THRESHOLD), today).orElse(""),
                repository.get(sheetId, SettingsRepository.ENTRY_DATE).orElse(""),
                gradeGrace,
                gradeProof,
                repository.get(sheetId, SettingsRepository.POT).orElse(""),
                repository.parent(sheetId),
                Integer.toString(repository.fiscalStartMonth(sheetId)),
                repository.get(sheetId, SettingsRepository.ALERT_THRESHOLD).orElse(""),
                SettingsRepository.on(h.get(SettingsRepository.ROUNDING), today).orElse(""),
                SettingsRepository.on(h.get(SettingsRepository.REVIEW_THRESHOLD), today).orElse(""),
                repository.get(sheetId, SettingsRepository.ESCALATE_AFTER).orElse(""),
                repository.get(sheetId, SettingsRepository.REVIEW_SLA).orElse(""),
                repository.get(sheetId, SettingsRepository.PROOF_KINDS).orElse(""),
                repository.get(sheetId, SettingsRepository.DEFAULT_GRADE).orElse(""),
                gradeClerk,
                repository.get(sheetId, SettingsRepository.SCORE_MID).orElse(""),
                repository.get(sheetId, SettingsRepository.SCORE_HIGH).orElse(""),
                repository.get(sheetId, SettingsRepository.SCORE_LOG).orElse(""),
                repository.get(sheetId, SettingsRepository.MAX_OPEN).orElse(""),
                repository.get(sheetId, SettingsRepository.PENDING_SLA).orElse(""),
                repository.policyVersions(sheetId).stream().map(d -> d == null ? "" : d.toString()).toList());
    }
}
