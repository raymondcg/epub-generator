package org.webnerdbot.logging;

import java.util.List;

import org.springframework.stereotype.Service;

/**
 * Generator stays snapshot-only; WARN/ERROR rows are not persisted here.
 */
@Service
public class NoopWorkflowIssueStore implements WorkflowIssueStore {

    @Override
    public void save( WorkflowIssue issue ) {
        // Logs and Prometheus are the generator pathways.
    }

    @Override
    public void deleteByBookIdAndWorkflow( String bookId, String workflow ) {
        // No local issue table.
    }

    @Override
    public List<WorkflowIssue> find( String workflow, String bookId, String severity, String issueCode ) {
        return List.of();
    }
}
