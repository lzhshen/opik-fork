package com.opik.enterprise.workspace.domain.workspace;

/** Someone about to be put into a workspace, with the facts the workspace judges them by (rule 2). */
public record Candidate(String account, boolean employee, boolean platformAdmin) {

    /** Can be a member: someone in the employee directory, and not a platform admin (who manages every workspace). */
    public boolean admissible() {
        return employee && !platformAdmin;
    }
}
