package org.webnerdbot.config;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;

/**
 * Refuses startup when {@code EPUB_STACK_SCHEMA_VERSION} is blank or differs from {@link StackSchema#VERSION}. Runs
 * after config data loads so the {@code application.yml} placeholder is resolved. The expected version is included in
 * the message; the configured value is included so the mismatch is visible. No secrets are read.
 */
public class StackSchemaEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment( ConfigurableEnvironment environment, SpringApplication application ) {
        String configured = environment.getProperty( StackSchema.PROPERTY );
        if ( !StringUtils.hasText( configured ) ) {
            throw new IllegalStateException( "EPUB_STACK_SCHEMA_VERSION is required and must be " + StackSchema.VERSION
                    + ". Refusing to start." );
        }
        String actual = configured.trim();
        if ( !StackSchema.VERSION.equals( actual ) ) {
            throw new IllegalStateException( "EPUB_STACK_SCHEMA_VERSION " + actual + " does not match this build ("
                    + StackSchema.VERSION + "). Refusing to start." );
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
