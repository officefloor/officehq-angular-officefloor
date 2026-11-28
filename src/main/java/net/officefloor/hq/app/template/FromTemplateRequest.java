package net.officefloor.hq.app.template;

/** Who adds a claim from a template, the person it is for, and the template's name. */
public record FromTemplateRequest(String by, Long personId, String name) {
}
