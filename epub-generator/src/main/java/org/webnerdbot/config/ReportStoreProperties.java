package org.webnerdbot.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "epub.report-store")
public class ReportStoreProperties {

    /**
     * Maximum number of EpubCheck reports retained in memory. Oldest entries are evicted when exceeded.
     */
    private int maxEntries = 100;

    /**
     * Time-to-live for retained reports.
     */
    private Duration ttl = Duration.ofMinutes( 15 );

    public int getMaxEntries() {
        return maxEntries;
    }

    public void setMaxEntries( int maxEntries ) {
        this.maxEntries = maxEntries;
    }

    public Duration getTtl() {
        return ttl;
    }

    public void setTtl( Duration ttl ) {
        this.ttl = ttl;
    }
}
