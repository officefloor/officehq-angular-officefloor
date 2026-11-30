/** A grade a person holds from a date (yyyy-mm-dd); a null from-date applies from the beginning of time. */
export interface GradeFrom {
  grade: string;
  from: string | null;
}

/** A hold on a person from a date to an optional to-date (yyyy-mm-dd, both inclusive); a null from-date runs
 *  from the beginning of time, a null to-date without end. */
export interface HoldFrom {
  from: string | null;
  to: string | null;
}

/** Whether a date (yyyy-mm-dd) falls within any of the holds. */
export function heldOn(holds: readonly HoldFrom[], date: string): boolean {
  return holds.some((h) => (h.from === null || h.from <= date) && (h.to === null || h.to >= date));
}

/** A person's recorded grades, the one from the start first, then by from-date. */
export type GradeHistory = readonly GradeFrom[];

/** The grade in force on a date (yyyy-mm-dd): the one whose from-date is the latest on or before it. */
export function gradeOn(grades: GradeHistory, date: string): string | undefined {
  let found: string | undefined;
  for (const g of grades) {
    if (g.from === null || g.from <= date) found = g.grade;
  }
  return found;
}
