package org.webnerdbot.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

public class StackSchemaEnvironmentPostProcessorTest {

    private final StackSchemaEnvironmentPostProcessor processor = new StackSchemaEnvironmentPostProcessor();

    @Test
    void should_rejectStartup_when_schemaVersionMissing() {
        MockEnvironment environment = new MockEnvironment();

        assertThatThrownBy( () -> processor.postProcessEnvironment( environment, new SpringApplication() ) )
                .isInstanceOf( IllegalStateException.class ).hasMessageContaining( "EPUB_STACK_SCHEMA_VERSION" )
                .hasMessageContaining( StackSchema.VERSION );
    }

    @Test
    void should_rejectStartup_when_schemaVersionMismatches() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty( StackSchema.PROPERTY, "0.0.0" );

        assertThatThrownBy( () -> processor.postProcessEnvironment( environment, new SpringApplication() ) )
                .isInstanceOf( IllegalStateException.class ).hasMessageContaining( "0.0.0" )
                .hasMessageContaining( StackSchema.VERSION );
    }

    @Test
    void should_allowStartup_when_schemaVersionMatches() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty( StackSchema.PROPERTY, StackSchema.VERSION );

        assertThatCode( () -> processor.postProcessEnvironment( environment, new SpringApplication() ) )
                .doesNotThrowAnyException();
    }
}
