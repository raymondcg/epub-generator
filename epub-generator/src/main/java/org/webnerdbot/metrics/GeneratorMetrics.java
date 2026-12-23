package org.webnerdbot.metrics;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * Generator phase timers for snapshot read, render/zip, EpubCheck, and total generate.
 */
@Component
public class GeneratorMetrics {

    private final MeterRegistry registry;

    public GeneratorMetrics( MeterRegistry registry ) {
        this.registry = registry == null ? new SimpleMeterRegistry() : registry;
    }

    public static GeneratorMetrics noop() {
        return new GeneratorMetrics( new SimpleMeterRegistry() );
    }

    public long start() {
        return System.nanoTime();
    }

    public void record( String phase, long startedNs ) {
        Timer.builder( "epub.generator.duration" ).tag( "phase", phase == null ? "unknown" : phase )
                .publishPercentileHistogram().maximumExpectedValue( Duration.ofMinutes( 10 ) ).register( registry )
                .record( Math.max( 0L, System.nanoTime() - startedNs ), TimeUnit.NANOSECONDS );
    }
}
