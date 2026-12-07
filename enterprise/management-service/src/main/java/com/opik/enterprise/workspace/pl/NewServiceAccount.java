package com.opik.enterprise.workspace.pl;

/**
 * A service account just added: a manager's application waiting for approval ({@code initialKey} null), or one a
 * platform admin created, in effect with its first key ({@code initialKey}, whose secret is answered this once).
 */
public record NewServiceAccount(ServiceAccountItem serviceAccount, IssuedApiKey initialKey) {
}
