package org.webnerdbot.generator;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class CustomReportStore {

    private final int maxEntries;
    private final Duration ttl;
    private final Map<String, TimedReport> reports;

    public CustomReportStore( int maxEntries ) {
        this( maxEntries, Duration.ofMinutes( 15 ) );
    }

    public CustomReportStore( int maxEntries, Duration ttl ) {
        if ( maxEntries < 1 ) {
            throw new IllegalArgumentException( "maxEntries must be at least 1" );
        }
        if ( ttl == null || ttl.isNegative() || ttl.isZero() ) {
            throw new IllegalArgumentException( "ttl must be positive" );
        }
        this.maxEntries = maxEntries;
        this.ttl = ttl;
        this.reports = new LinkedHashMap<>( 16, 0.75f, false ) {

            @Override
            protected boolean removeEldestEntry( Map.Entry<String, TimedReport> eldest ) {
                return size() > CustomReportStore.this.maxEntries;
            }
        };
    }

    public synchronized void put( String bookId, EpubCheckReportDto report ) {
        purgeExpired();
        reports.remove( bookId );
        reports.put( bookId, new TimedReport( report, Instant.now() ) );
    }

    public synchronized Optional<EpubCheckReportDto> get( String bookId ) {
        purgeExpired();
        TimedReport timed = reports.get( bookId );
        return timed == null ? Optional.empty() : Optional.of( timed.report() );
    }

    public synchronized List<EpubCheckReportDto> getAll() {
        purgeExpired();
        List<EpubCheckReportDto> values = new ArrayList<>();
        for ( TimedReport timed : reports.values() ) {
            values.add( timed.report() );
        }
        return values;
    }

    public synchronized void clear() {
        reports.clear();
    }

    public int getMaxEntries() {
        return maxEntries;
    }

    public Duration getTtl() {
        return ttl;
    }

    private void purgeExpired() {
        Instant cutoff = Instant.now().minus( ttl );
        reports.entrySet().removeIf( entry -> entry.getValue().storedAt().isBefore( cutoff ) );
    }

    private record TimedReport( EpubCheckReportDto report, Instant storedAt ) {
    }
}
