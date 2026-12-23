package org.webnerdbot.config;

import java.util.Locale;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.webnerdbot.generator.CustomReportStore;
import org.webnerdbot.generator.GeneratorService;
import org.webnerdbot.generator.util.FileHelper;
import org.webnerdbot.generator.util.TemplateCreation;
import org.webnerdbot.metrics.GeneratorMetrics;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import freemarker.template.TemplateExceptionHandler;

@Configuration
@EnableConfigurationProperties({ ReportStoreProperties.class, GeneratorProperties.class })
public class CommonConfig {

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule( new JavaTimeModule() );
        return mapper;
    }

    @Bean
    public GeneratorService generatorService( TemplateCreation templateCreation, FileHelper fileHelper,
            CustomReportStore customReportStore, GeneratorMetrics generatorMetrics,
            GeneratorProperties generatorProperties ) {
        return new GeneratorService( templateCreation, fileHelper, customReportStore, generatorMetrics,
                generatorProperties.resolvedContentLayout() );
    }

    @Bean
    public FileHelper fileHelper() {
        return new FileHelper();
    }

    @Bean
    public CustomReportStore customReportStore( ReportStoreProperties reportStoreProperties ) {
        return new CustomReportStore( reportStoreProperties.getMaxEntries(), reportStoreProperties.getTtl() );
    }

    @Bean
    public TemplateCreation templateCreation() {
        freemarker.template.Configuration cfg = new freemarker.template.Configuration(
                freemarker.template.Configuration.VERSION_2_3_35 );
        cfg.setClassForTemplateLoading( TemplateCreation.class, "/templates" );
        cfg.setDefaultEncoding( "UTF-8" );
        cfg.setLocale( Locale.US );
        // OPF id/idref and chapter hrefs must stay NCName-safe; locale grouping (e.g. 1,000) breaks EpubCheck.
        cfg.setNumberFormat( "computer" );
        cfg.setTemplateExceptionHandler( TemplateExceptionHandler.RETHROW_HANDLER );
        return new TemplateCreation( cfg );
    }
}
