package com.opik.enterprise.workspace.domain.workspace;

/** The person cannot be put into a workspace: not in the employee directory, or a platform admin. */
public class CandidateNotAdmissibleException extends RuntimeException {

    CandidateNotAdmissibleException(String account) {
        super("Only employees who are not platform admins can be members: " + account);
    }
}
