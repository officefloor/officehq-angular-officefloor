package net.officefloor.hq.app.person;

/** A person moved in the list, with their new place counting from 1. */
public record PersonMoved(long personId, int position) {
}
