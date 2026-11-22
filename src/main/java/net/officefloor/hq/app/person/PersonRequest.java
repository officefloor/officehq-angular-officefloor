package net.officefloor.hq.app.person;

/** Request body to add or change a person: who is acting, and the person's name and grade, the date
 * the grade is in force from (blank: the sheet's today), and (when changing) the version of the
 * person the form loaded; their own terms in days (blank or null: none); their contact (blank or null: none);
 * their tags, comma separated (blank: none; null: left as they are). */
public record PersonRequest(String user, String name, String grade, String gradeFrom, Long version, String terms, String contact, String tags) {
}
