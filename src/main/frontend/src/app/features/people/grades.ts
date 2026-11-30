/** A grade a person holds from a date (yyyy-mm-dd); a null from-date applies from the beginning of time. */
export interface GradeFrom {
  grade: string;
  from: string | null;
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
