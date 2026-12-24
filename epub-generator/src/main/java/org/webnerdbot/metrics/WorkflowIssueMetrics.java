package org.webnerdbot.metrics;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * Low-cardinality WARN/ERROR counters. No bookId or URL labels.
 */
@Component
public class WorkflowIssueMetrics {

    private final MeterRegistry registry;

    public WorkflowIssueMetrics( MeterRegistry registry ) {
        this.registry = registry == null ? new SimpleMeterRegistry() : registry;
    }

    public static WorkflowIssueMetrics noop() {
        return new WorkflowIssueMetrics( new SimpleMeterRegistry() );
    }

    /**
     * @param workflow
     *            crawl, toc, or generate
     * @param severity
     *            WARN or ERROR
     * @param issueCode
     *            stable issue code
     */
    public void count( String workflow, String severity, String issueCode ) {
        Counter.builder( "epub.workflow.issues" ).tag( "workflow", safe( workflow ) )
                .tag( "severity", safe( severity ) ).tag( "issueCode", safe( issueCode ) ).register( registry )
                .increment();
    }

    private static String safe( String value ) {
        return value == null || value.isBlank() ? "unknown" : value;
    }
}
