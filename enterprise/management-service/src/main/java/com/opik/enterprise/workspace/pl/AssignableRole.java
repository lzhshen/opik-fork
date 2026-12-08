package com.opik.enterprise.workspace.pl;

/**
 * A role a workspace manager may give a member ({@code listAssignableRoles}): Manage, Write, Annotate, Read first,
 * then the custom roles. {@code kind} is {@code BUILT_IN} or {@code CUSTOM}; {@code description} is what a custom role
 * is for, as typed, {@code null} for the built-in ones (the page has their wording in both languages).
 */
public record AssignableRole(String id, String name, String kind, String description) {
}
