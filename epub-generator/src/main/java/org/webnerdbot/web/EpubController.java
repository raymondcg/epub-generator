package org.webnerdbot.web;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.webnerdbot.book.BookCacheReader;
import org.webnerdbot.generator.CustomReportStore;
import org.webnerdbot.generator.EpubCheckReportDto;
import org.webnerdbot.generator.GenerationResult;
import org.webnerdbot.generator.GeneratorService;
import org.webnerdbot.generator.PathTokens;
import org.webnerdbot.metrics.GeneratorMetrics;
import org.webnerdbot.model.Book;

@RestController
@RequestMapping("/api/v1/epub")
public class EpubController {

    private static final MediaType EPUB_MEDIA_TYPE = MediaType.parseMediaType( "application/epub+zip" );

    private final GeneratorService generatorService;
    private final CustomReportStore customReportStore;
    private final BookCacheReader bookCacheReader;
    private final GeneratorMetrics generatorMetrics;

    public EpubController( GeneratorService generatorService, CustomReportStore customReportStore,
            BookCacheReader bookCacheReader, GeneratorMetrics generatorMetrics ) {
        this.generatorService = generatorService;
        this.customReportStore = customReportStore;
        this.bookCacheReader = bookCacheReader;
        this.generatorMetrics = generatorMetrics == null ? GeneratorMetrics.noop() : generatorMetrics;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> generate( @RequestPart("bookId") String bookId,
            @RequestPart("cover") MultipartFile cover ) throws IOException {
        if ( bookId == null || bookId.isBlank() ) {
            throw new IllegalArgumentException( "bookId part is required" );
        }
        if ( cover == null || cover.isEmpty() ) {
            throw new IllegalArgumentException( "Cover image part is required" );
        }

        long startedNs = generatorMetrics.start();
        try {
            Book book = bookCacheReader.findById( bookId.trim() )
                    .orElseThrow( () -> new BookNotFoundException( bookId.trim() ) );

            GenerationResult result = generatorService.generateEpub( book, cover.getBytes(), cover.getContentType() );
            String safeFileName = sanitizeFileName( result.epubFileName(), book.getId() );
            boolean valid = result.report().getFatalErrorCount() == 0 && result.report().getErrorCount() == 0;
            return ResponseEntity.ok().contentType( EPUB_MEDIA_TYPE )
                    .header( HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFileName + "\"" )
                    .header( "X-EpubCheck-Valid", Boolean.toString( valid ) )
                    .header( "X-EpubCheck-Fatal", Integer.toString( result.report().getFatalErrorCount() ) )
                    .header( "X-EpubCheck-Errors", Integer.toString( result.report().getErrorCount() ) )
                    .header( "X-EpubCheck-Warnings", Integer.toString( result.report().getWarningCount() ) )
                    .body( result.epubBytes() );
        } finally {
            generatorMetrics.record( "total", startedNs );
        }
    }

    @GetMapping("/reports")
    public ResponseEntity<?> reports( @RequestParam(value = "bookId", required = false) String bookId ) {
        if ( bookId == null || bookId.isBlank() ) {
            List<EpubCheckReportDto> all = customReportStore.getAll();
            return ResponseEntity.ok( all );
        }
        return customReportStore.get( bookId ).<ResponseEntity<?>> map( ResponseEntity::ok )
                .orElseGet( () -> ResponseEntity.status( HttpStatus.NOT_FOUND ).build() );
    }

    static String sanitizeFileName( String fileName, String fallbackBookId ) {
        return PathTokens.safeEpubFileName( fileName, fallbackBookId );
    }
}
