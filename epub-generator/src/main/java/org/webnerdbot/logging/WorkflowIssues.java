package org.webnerdbot.logging;

/**
 * Builds {@link WorkflowIssue} rows for generate.
 */
public final class WorkflowIssues {

    private WorkflowIssues() {
    }

    /**
     * @param workflow
     *            generate
     * @param phase
     *            phase name
     * @param bookId
     *            catalog id
     * @param host
     *            unused on generator
     * @param issueCode
     *            stable code
     * @param message
     *            operator message
     * @return unsaved issue
     */
    public static WorkflowIssue of( String workflow, String phase, String bookId, String host, String issueCode,
            String message ) {
        WorkflowIssue issue = new WorkflowIssue();
        issue.setWorkflow( workflow );
        issue.setPhase( phase );
        issue.setBookId( bookId );
        issue.setHost( host );
        issue.setIssueCode( issueCode );
        issue.setMessage( message );
        return issue;
    }
}
