package org.webnerdbot.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class GeneratorMetricsTest {

    @Test
    void should_recordGeneratorPhaseTimers() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        GeneratorMetrics metrics = new GeneratorMetrics( registry );
        long started = metrics.start();
        metrics.record( "snapshot", started );
        metrics.record( "render", started );
        metrics.record( "epubcheck", started );
        metrics.record( "total", started );

        assertThat( registry.find( "epub.generator.duration" ).tag( "phase", "snapshot" ).timer() ).isNotNull();
        assertThat( registry.find( "epub.generator.duration" ).tag( "phase", "render" ).timer() ).isNotNull();
        assertThat( registry.find( "epub.generator.duration" ).tag( "phase", "epubcheck" ).timer() ).isNotNull();
        assertThat( registry.find( "epub.generator.duration" ).tag( "phase", "total" ).timer() ).isNotNull();
    }
}
