package net.officefloor.hq.app.settings;

import java.util.List;

/** A sheet's settings: the roles assigned, by user name, the clerk limit (two decimals; null: no limit) and the floor (two decimals) and the terms in days, the late percent and the policy date (yyyy-mm-dd; null: blank, the sheet's today) and the date period numbering runs from (yyyy-mm-dd; null: off), and the proof threshold and the note threshold (two decimals; null: none), the terms of each grade that has its own, by grade; the figures are those in force on the sheet's today, and history holds every value recorded for each dated setting, by key, oldest from-date first; permissions holds the permission entries set, by action (comma separated roles), a blank one left out; graceDays is the whole days of grace before a period closes itself (null: off); delegations holds the delegations of the steward role, in the order made; entryDate is the default date of a new claim (yyyy-mm-dd; null: off, the sheet's today); holidays holds the sheet's holidays (yyyy-mm-dd), earliest first; gradeGrace holds the grace days of each grade that has some in force on the sheet's today, by grade; voidReasons holds the sheet's void reasons, in the order added; templates holds the sheet's claim templates, by name; fiscalStartMonth is the month (1 to 12) each fiscal year starts on; pot is the amount shared out among the members of each balanced pool (two decimals; null: none); parent is the id of the sheet whose rates a grade with none in force falls back to (null: none). */
public record SettingsResponse(List<RoleResponse> roles, String clerkLimit, String floor, int terms, String latePct, String policyDate, String periodNumberingFrom, java.util.Map<String, Integer> gradeTerms, String cap, String proofThreshold, String noteThreshold,
        java.util.Map<String, List<DatedValue>> history,
        java.util.Map<String, String> permissions, Integer graceDays, List<DelegationResponse> delegations, String entryDate, List<String> holidays,
        java.util.Map<String, Integer> gradeGrace, List<String> voidReasons, List<TemplateResponse> templates,
        String pot, String parent, int fiscalStartMonth) {
}
