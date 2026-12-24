package org.webnerdbot.logging;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.webnerdbot.metrics.WorkflowIssueMetrics;

/**
 * INFO progress plus WARN/ERROR issue logging with a shared {@code createdAt}.
 */
@Component
public class WorkflowLog {

    private static final Logger LOGGER = LoggerFactory.getLogger( WorkflowLog.class );
    private static final DateTimeFormatter CREATED_AT = DateTimeFormatter.ISO_INSTANT;

    private final WorkflowIssueStore store;
    private final WorkflowIssueMetrics metrics;

    public WorkflowLog( WorkflowIssueStore store, WorkflowIssueMetrics metrics ) {
        this.store = store;
        this.metrics = metrics == null ? WorkflowIssueMetrics.noop() : metrics;
    }

    /**
     * @param template
     *            SLF4J template
     * @param args
     *            placeholders
     */
    public void infoProgress( String template, Object... args ) {
        LOGGER.info( template, args );
    }

    /**
     * @param issue
     *            warning to log and persist
     */
    public void warn( WorkflowIssue issue ) {
        emit( "WARN", issue, null );
    }

    /**
     * @param issue
     *            error to log and persist
     */
    public void error( WorkflowIssue issue ) {
        emit( "ERROR", issue, null );
    }

    /**
     * @param issue
     *            error to log and persist
     * @param thrown
     *            optional throwable
     */
    public void error( WorkflowIssue issue, Throwable thrown ) {
        emit( "ERROR", issue, thrown );
    }

    private void emit( String severity, WorkflowIssue issue, Throwable thrown ) {
        if ( issue == null ) {
            return;
        }
        Instant createdAt = issue.getCreatedAt() == null ? Instant.now() : issue.getCreatedAt();
        issue.setCreatedAt( createdAt );
        issue.setSeverity( severity );
        if ( issue.getService() == null || issue.getService().isBlank() ) {
            issue.setService( "epub-generator" );
        }
        String stamp = CREATED_AT.format( createdAt );
        if ( "ERROR".equals( severity ) ) {
            if ( thrown == null ) {
                LOGGER.error( "createdAt={} workflow={} phase={} bookId={} host={} issueCode={} message={}", stamp,
                        issue.getWorkflow(), issue.getPhase(), issue.getBookId(), issue.getHost(), issue.getIssueCode(),
                        issue.getMessage() );
            } else {
                LOGGER.error( "createdAt={} workflow={} phase={} bookId={} host={} issueCode={} message={}", stamp,
                        issue.getWorkflow(), issue.getPhase(), issue.getBookId(), issue.getHost(), issue.getIssueCode(),
                        issue.getMessage(), thrown );
            }
        } else {
            LOGGER.warn( "createdAt={} workflow={} phase={} bookId={} host={} issueCode={} message={}", stamp,
                    issue.getWorkflow(), issue.getPhase(), issue.getBookId(), issue.getHost(), issue.getIssueCode(),
                    issue.getMessage() );
        }
        if ( store != null ) {
            store.save( issue );
        }
        metrics.count( issue.getWorkflow(), severity, issue.getIssueCode() );
    }
}
