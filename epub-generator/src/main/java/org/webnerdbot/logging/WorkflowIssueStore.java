package org.webnerdbot.logging;

import java.util.List;

/**
 * Persistence for {@link WorkflowIssue} rows.
 */
public interface WorkflowIssueStore {

    /**
     * @param issue
     *            row to insert
     */
    void save( WorkflowIssue issue );

    /**
     * @param bookId
     *            catalog id
     * @param workflow
     *            crawl, toc, or generate
     */
    void deleteByBookIdAndWorkflow( String bookId, String workflow );

    /**
     * @param workflow
     *            optional filter
     * @param bookId
     *            optional filter
     * @param severity
     *            optional filter
     * @param issueCode
     *            optional filter
     * @return matching rows, newest first
     */
    List<WorkflowIssue> find( String workflow, String bookId, String severity, String issueCode );
}
