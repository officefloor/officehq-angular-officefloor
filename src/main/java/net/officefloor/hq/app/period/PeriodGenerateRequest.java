package net.officefloor.hq.app.period;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of generating monthly periods: the signed-in user and the from and to dates (yyyy-mm-dd; blank is the
 * sheet's today), or a fiscal year (yyyy; null when not given) whose twelve months are generated instead, or a
 * calendar year (yyyy; blank is the sheet's today's year; null when not given) whose four quarters are generated
 * instead, named yyyy-Q1 to yyyy-Q4.
 */
public record PeriodGenerateRequest(@NotBlank String user, String from, String to, String fiscalYear, String quarterYear) {
}
