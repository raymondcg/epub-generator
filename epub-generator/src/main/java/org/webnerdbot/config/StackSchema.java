package org.webnerdbot.config;

/**
 * Schema bundle this build was compiled against. Compose sets the same value on every service. A mismatch refuses
 * startup so an old image cannot run against a newer Liquibase bundle.
 */
public final class StackSchema {

    /**
     * Matches Liquibase through changeset {@code 014-chapter-intentionally-blank}.
     */
    public static final String VERSION = "1.8.0";

    /**
     * Resolved from {@code EPUB_STACK_SCHEMA_VERSION}.
     */
    public static final String PROPERTY = "app.stack.schema-version";

    private StackSchema() {
    }
}
