package org.webnerdbot.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.util.StringUtils;

/**
 * Fails startup when Postgres settings are blank. Credential values are never included in the failure message.
 */
public class PostgresEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment( ConfigurableEnvironment environment, SpringApplication application ) {
        List<String> missing = missingSettings( environment );
        if ( missing.isEmpty() ) {
            return;
        }
        throw new IllegalStateException( "Postgres configuration is missing " + String.join( ", ", missing )
                + ". Set DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, and DB_PASSWORD before startup." );
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    private static List<String> missingSettings( ConfigurableEnvironment environment ) {
        List<String> missing = new ArrayList<>();
        require( environment, "app.postgres.host", "DB_HOST", missing );
        require( environment, "app.postgres.name", "DB_NAME", missing );
        require( environment, "app.postgres.username", "DB_USERNAME", missing );
        require( environment, "app.postgres.password", "DB_PASSWORD", missing );
        if ( !validPort( environment.getProperty( "app.postgres.port" ) ) ) {
            missing.add( "DB_PORT" );
        }
        return missing;
    }

    private static void require( ConfigurableEnvironment environment, String key, String name, List<String> missing ) {
        if ( !StringUtils.hasText( environment.getProperty( key ) ) ) {
            missing.add( name );
        }
    }

    private static boolean validPort( String port ) {
        if ( !StringUtils.hasText( port ) ) {
            return false;
        }
        try {
            int value = Integer.parseInt( port.trim() );
            return value > 0 && value <= 65535;
        } catch ( NumberFormatException ex ) {
            return false;
        }
    }
}
