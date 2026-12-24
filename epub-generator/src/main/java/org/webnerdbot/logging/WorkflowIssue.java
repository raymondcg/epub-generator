package org.webnerdbot.logging;

import java.time.Instant;

/**
 * One WARN/ERROR row destined for stdout and {@code workflow_issues}.
 */
public class WorkflowIssue {

    private Instant createdAt;
    private String severity;
    private String workflow;
    private String phase;
    private String service;
    private String bookId;
    private String host;
    private Integer volumeSequence;
    private Integer chapterSequence;
    private String chapterUrl;
    private String issueCode;
    private String message;
    private String details = "{}";

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt( Instant createdAt ) {
        this.createdAt = createdAt;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity( String severity ) {
        this.severity = severity;
    }

    public String getWorkflow() {
        return workflow;
    }

    public void setWorkflow( String workflow ) {
        this.workflow = workflow;
    }

    public String getPhase() {
        return phase;
    }

    public void setPhase( String phase ) {
        this.phase = phase;
    }

    public String getService() {
        return service;
    }

    public void setService( String service ) {
        this.service = service;
    }

    public String getBookId() {
        return bookId;
    }

    public void setBookId( String bookId ) {
        this.bookId = bookId;
    }

    public String getHost() {
        return host;
    }

    public void setHost( String host ) {
        this.host = host;
    }

    public Integer getVolumeSequence() {
        return volumeSequence;
    }

    public void setVolumeSequence( Integer volumeSequence ) {
        this.volumeSequence = volumeSequence;
    }

    public Integer getChapterSequence() {
        return chapterSequence;
    }

    public void setChapterSequence( Integer chapterSequence ) {
        this.chapterSequence = chapterSequence;
    }

    public String getChapterUrl() {
        return chapterUrl;
    }

    public void setChapterUrl( String chapterUrl ) {
        this.chapterUrl = chapterUrl;
    }

    public String getIssueCode() {
        return issueCode;
    }

    public void setIssueCode( String issueCode ) {
        this.issueCode = issueCode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage( String message ) {
        this.message = message;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails( String details ) {
        this.details = details == null || details.isBlank() ? "{}" : details;
    }
}
