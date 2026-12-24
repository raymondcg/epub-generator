package org.webnerdbot.generator;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.apache.commons.io.IOUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.webnerdbot.generator.util.FileHelper;
import org.webnerdbot.generator.util.TemplateCreation;
import org.webnerdbot.metrics.GeneratorMetrics;
import org.webnerdbot.model.Book;
import org.webnerdbot.model.Chapter;

import com.adobe.epubcheck.api.EpubCheck;

public class GeneratorService {

    private static final Logger LOGGER = LogManager.getLogger( GeneratorService.class );
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern( "yyyy-MM-dd" );

    private final TemplateCreation templateCreation;
    private final FileHelper fileHelper;
    private final CustomReportStore customReportStore;
    private final GeneratorMetrics generatorMetrics;
    private final ContentLayout contentLayout;

    public GeneratorService( TemplateCreation templateCreation, FileHelper fileHelper,
            CustomReportStore customReportStore ) {
        this( templateCreation, fileHelper, customReportStore, GeneratorMetrics.noop(), ContentLayout.PER_CHAPTER );
    }

    @Autowired
    public GeneratorService( TemplateCreation templateCreation, FileHelper fileHelper,
            CustomReportStore customReportStore, GeneratorMetrics generatorMetrics ) {
        this( templateCreation, fileHelper, customReportStore, generatorMetrics, ContentLayout.PER_CHAPTER );
    }

    public GeneratorService( TemplateCreation templateCreation, FileHelper fileHelper,
            CustomReportStore customReportStore, GeneratorMetrics generatorMetrics, ContentLayout contentLayout ) {
        this.templateCreation = templateCreation;
        this.fileHelper = fileHelper;
        this.customReportStore = customReportStore;
        this.generatorMetrics = generatorMetrics == null ? GeneratorMetrics.noop() : generatorMetrics;
        this.contentLayout = contentLayout == null ? ContentLayout.PER_CHAPTER : contentLayout;
    }

    /**
     * Builds a single EPUB in memory from the given book and cover image bytes, validates with EpubCheck, and stores
     * the latest report for the book id.
     */
    public GenerationResult generateEpub( Book book, byte[] coverBytes ) {
        return generateEpub( book, coverBytes, null );
    }

    public GenerationResult generateEpub( Book book, byte[] coverBytes, String coverContentType ) {
        if ( book == null ) {
            throw new IllegalArgumentException( "Book is required" );
        }
        String rawBookId = book.getBookIdString();
        if ( rawBookId == null || rawBookId.isBlank() ) {
            throw new IllegalArgumentException( "Book id is required" );
        }
        String snapshotKey = rawBookId.trim();
        String pathToken = PathTokens.safeToken( snapshotKey, "book" );
        if ( coverBytes == null || coverBytes.length == 0 ) {
            throw new IllegalArgumentException( "Cover image is required" );
        }

        CoverFormat coverFormat = CoverFormat.from( coverContentType, coverBytes );

        List<Chapter> chapters = new ArrayList<>();
        if ( book.getChapters() != null ) {
            for ( Chapter chapter : book.getChapters() ) {
                if ( chapter.getBody() != null && !chapter.getBody().isEmpty() ) {
                    chapters.add( chapter );
                }
            }
        }
        Collections.sort( chapters );
        assignMissingSequences( chapters );
        fillBlankChapterTitles( chapters );

        String title = book.getTitle() != null ? XmlChars.stripIllegal( book.getTitle() ) : snapshotKey;
        String currentChapter = book.getCurrentChapter();
        book.setChapters( List.of() );
        GenerationResult result = createEpub( chapters, book.getCrawldate(), snapshotKey, pathToken, title,
                book.getAuthor(), book.getTranslator(), book.getEditor(), book.getPublisher(), book.getSubject(),
                book.getDescription(), currentChapter, coverBytes, coverFormat );

        customReportStore.put( snapshotKey, result.report() );
        return result;
    }

    private GenerationResult createEpub( List<Chapter> chapters, LocalDate crawlDate, String snapshotKey,
            String pathToken, String bookTitle, String author, String translator, String editor, String publisher,
            String subject, String description, String currentChapter, byte[] coverBytes, CoverFormat coverFormat ) {
        Instant start = Instant.now();
        String normalizedName = PathTokens
                .safeToken( bookTitle == null ? "" : bookTitle.replaceAll( "[\\\\/:*?\"<>|]", "" ).strip(), pathToken );
        CustomReport customReport = new CustomReport( normalizedName );
        LOGGER.info( "{} ePub -- Started", bookTitle );

        String epubFileName = normalizedName + ".epub";
        String coverFileName = coverFormat.fileName( pathToken );

        long renderStartedNs = generatorMetrics.start();
        Map<String, String> zipContentsNotCompressed = new HashMap<>();
        zipContentsNotCompressed.put( "mimetype", "application/epub+zip" );

        Map<String, String> zipContentsCompress = new HashMap<>();
        zipContentsCompress.put( "META-INF/container.xml", createContainerXml() );
        zipContentsCompress.put( "OEBPS/content.opf", createOpf( crawlDate, pathToken, bookTitle, author, publisher,
                subject, description, chapters, coverFileName, coverFormat.getMediaType() ) );
        zipContentsCompress.put( "OEBPS/toc.xhtml", createTocHtml( chapters ) );
        zipContentsCompress.put( "OEBPS/css/style.css", getStyleSheet() );
        zipContentsCompress.put( "OEBPS/cover.xhtml", createCoverHtml( bookTitle, author, coverFileName ) );
        zipContentsCompress.put( "OEBPS/preface_001.xhtml",
                createPreface( author, translator, editor, chapters, currentChapter ) );
        zipContentsCompress.put( "OEBPS/copyright.xhtml", createCopyright( bookTitle, author ) );
        if ( contentLayout.perChapter() ) {
            for ( Chapter chapter : chapters ) {
                String href = chapterFileName( chapter );
                zipContentsCompress.put( "OEBPS/" + href, createChapter( chapter ) );
            }
        } else {
            zipContentsCompress.put( "OEBPS/content.xhtml", createContent( bookTitle, chapters ) );
        }

        byte[] epubBytes;
        try {
            epubBytes = fileHelper.zip( zipContentsNotCompressed, zipContentsCompress, coverFileName, coverBytes );
        } catch ( IOException e ) {
            throw new UncheckedIOException( "Failed to create EPUB " + epubFileName, e );
        } finally {
            generatorMetrics.record( "render", renderStartedNs );
        }
        zipContentsCompress.clear();
        zipContentsNotCompressed.clear();
        for ( Chapter chapter : chapters ) {
            chapter.setBody( null );
        }
        chapters.clear();

        LOGGER.info( "{} ePub -- created", bookTitle );
        long checkStartedNs = generatorMetrics.start();
        try {
            customReport = validateEpub( bookTitle, epubFileName, epubBytes, customReport, start );
        } finally {
            generatorMetrics.record( "epubcheck", checkStartedNs );
        }
        EpubCheckReportDto reportDto = new EpubCheckReportDto( snapshotKey, customReport );
        return new GenerationResult( epubBytes, epubFileName, reportDto );
    }

    private CustomReport validateEpub( String bookTitle, String epubFileName, byte[] epubBytes,
            CustomReport customReport, Instant start ) {
        EpubCheck epubcheck = new EpubCheck( new ByteArrayInputStream( epubBytes ), customReport, epubFileName );

        if ( epubcheck.doValidate() == 0 ) {
            LOGGER.info( "{} ePub -- valid", bookTitle );
        } else {
            LOGGER.warn( "{} ePub -- NOT valid", bookTitle );
        }
        LOGGER.info( "{} ePub -- Fatal Errors {}, Errors {}, Warnings {} ", bookTitle,
                customReport.getFatalErrorCount(), customReport.getErrorCount(), customReport.getWarningCount() );

        Instant finish = Instant.now();
        long timeElapsed = Duration.between( start, finish ).toMillis();
        LOGGER.info( "{} ePub -- Complete in {} ms.", bookTitle, timeElapsed );
        return customReport;
    }

    private String getStyleSheet() {
        try {
            return IOUtils.toString( this.getClass().getResourceAsStream( "/templates/style.css" ), "UTF-8" );
        } catch ( IOException e ) {
            throw new UncheckedIOException( "Problem reading the style.css file", e );
        }
    }

    private String createTocHtml( List<Chapter> chapters ) {
        Map<String, Object> input = new HashMap<>();
        input.put( "chapters", chapters );
        input.put( "perChapter", contentLayout.perChapter() );
        return templateCreation.createString( input, "toc.ftl" );
    }

    private String createChapter( Chapter chapter ) {
        Map<String, Object> input = new HashMap<>();
        input.put( "chapter", chapter );
        input.put( "renderedBody", renderChapterBodyHtml( chapter.getBody() ) );
        return templateCreation.createString( input, "chapter.ftl" );
    }

    private String createContent( String bookTitle, List<Chapter> chapters ) {
        List<Map<String, Object>> renderedChapters = new ArrayList<>();
        for ( Chapter chapter : chapters ) {
            Map<String, Object> item = new HashMap<>();
            item.put( "chapter", chapter );
            item.put( "renderedBody", renderChapterBodyHtml( chapter.getBody() ) );
            renderedChapters.add( item );
        }
        Map<String, Object> input = new HashMap<>();
        input.put( "bookTitle", metadata( bookTitle ) );
        input.put( "renderedChapters", renderedChapters );
        return templateCreation.createString( input, "content.ftl" );
    }

    /**
     * Escape and paragraph-wrap prose; XHTML-normalize {@code
     *
    <table>
     * } islands and lift them out of {@code
     *
    <p>
     * }.
     */
    static String renderChapterBodyHtml( String body ) {
        if ( body == null || body.isBlank() ) {
            return "<p></p>";
        }
        String stripped = XmlChars.stripIllegal( body );
        if ( !stripped.toLowerCase().contains( "<table" ) ) {
            return wrapParagraphs( escapeXml( stripped ) );
        }
        List<String> rawTables = new ArrayList<>();
        String extracted = XhtmlTables.extractOutermostTables( stripped, rawTables, "__EPUB_GEN_TABLE_" );
        List<String> tables = new ArrayList<>();
        for ( String rawTable : rawTables ) {
            tables.add( XhtmlTables.toXhtml( rawTable ) );
        }
        String withMarkers = wrapParagraphs( escapeXml( extracted ) );
        for ( int i = 0; i < tables.size(); i++ ) {
            String marker = "__EPUB_GEN_TABLE_" + i + "__";
            String table = tables.get( i );
            // Prefer replacing a whole paragraph so tables are not nested under <p>.
            withMarkers = withMarkers.replace( "<p>" + marker + "</p>", table );
            if ( withMarkers.contains( marker ) ) {
                withMarkers = withMarkers.replace( marker, "</p>" + table + "<p>" );
            }
        }
        return withMarkers.replace( "<p></p>", "" );
    }

    private static String wrapParagraphs( String escaped ) {
        return "<p>" + escaped.replace( "\n", "</p>\n\t\t<p>" ) + "</p>";
    }

    private static String escapeXml( String raw ) {
        String stripped = XmlChars.stripIllegal( raw );
        return stripped.replace( "&", "&amp;" ).replace( "<", "&lt;" ).replace( ">", "&gt;" ).replace( "\"", "&quot;" );
    }

    /**
     * Blank titles fail EpubCheck {@code title} and nav text rules. Use {@code Chapter {sequence}} instead.
     */
    static void fillBlankChapterTitles( List<Chapter> chapters ) {
        if ( chapters == null ) {
            return;
        }
        for ( Chapter chapter : chapters ) {
            String title = chapter.getTitle() == null ? "" : XmlChars.stripIllegal( chapter.getTitle() ).strip();
            if ( title.isBlank() ) {
                int sequence = chapter.getChapterSequence() == null ? 1 : chapter.getChapterSequence();
                chapter.setTitle( "Chapter " + sequence );
            } else {
                chapter.setTitle( title );
            }
        }
    }

    private String createOpf( LocalDate crawlDate, String bookIdString, String title, String author, String publisher,
            String subject, String description, List<Chapter> chapters, String coverFileName, String coverMediaType ) {
        LocalDate effectiveCrawlDate = crawlDate != null ? crawlDate : LocalDate.now();
        String dateString = effectiveCrawlDate.format( DATE_FORMAT );
        String modifiedDate = LocalDateTime.now().format( DateTimeFormatter.ofPattern( "yyyy-MM-dd'T'HH:mm:ss'Z'" ) );

        Map<String, Object> input = new HashMap<>();
        input.put( "bookId", bookIdString );
        input.put( "title", metadata( title ) );
        input.put( "author", metadata( author ) );
        input.put( "publisher", metadata( publisher ) );
        input.put( "subject", metadata( subject ) );
        input.put( "crawldate", dateString );
        input.put( "modifieddate", modifiedDate );
        input.put( "description", metadata( description ) );
        input.put( "coverFileName", metadata( coverFileName ) );
        input.put( "coverMediaType", metadata( coverMediaType ) );
        input.put( "chapters", chapters );
        input.put( "perChapter", contentLayout.perChapter() );
        return templateCreation.createString( input, "bookopf.ftl" );
    }

    private String createCoverHtml( String title, String author, String coverFileName ) {
        Map<String, Object> input = new HashMap<>();
        input.put( "title", metadata( title ) );
        input.put( "author", metadata( author ) );
        input.put( "coverFileName", metadata( coverFileName ) );
        return templateCreation.createString( input, "cover.ftl" );
    }

    private String createPreface( String author, String translator, String editor, List<Chapter> chapters,
            String currentChapter ) {
        Map<String, Object> input = new HashMap<>();
        input.put( "author", metadata( author ) );
        input.put( "translator", metadata( translator ) );
        input.put( "editor", metadata( editor ) );
        int withBody = 0;
        int flaggedUpdate = 0;
        int unavailableNoBody = 0;
        for ( Chapter chapter : chapters ) {
            boolean hasBody = chapter.getBody() != null && !chapter.getBody().isBlank();
            if ( hasBody ) {
                withBody++;
            }
            if ( chapter.isUpdate() ) {
                flaggedUpdate++;
            }
            // Orchestrator fills Amazon placeholder text for unavailable chapters that had no body;
            // stubbed titles mean a prior body was kept.
            if ( chapter.isSourceUnavailable() ) {
                String title = chapter.getTitle() == null ? "" : chapter.getTitle();
                if ( !title.contains( "(stubbed)" ) ) {
                    unavailableNoBody++;
                }
            }
        }
        input.put( "totalChapters", chapters.size() );
        input.put( "chaptersWithBody", withBody );
        input.put( "chaptersFlaggedUpdate", flaggedUpdate );
        input.put( "chaptersSourceUnavailableNoBody", unavailableNoBody );
        putLastRead( input, chapters, currentChapter );
        return templateCreation.createString( input, "preface_001.ftl" );
    }

    void putLastRead( Map<String, Object> input, List<Chapter> chapters, String currentChapter ) {
        if ( currentChapter == null || currentChapter.isBlank() ) {
            return;
        }
        String needle = currentChapter.strip();
        for ( Chapter chapter : chapters ) {
            String title = chapter.getTitle() == null ? "" : chapter.getTitle().strip();
            String withoutStub = stripStubbedSuffix( title );
            if ( title.equalsIgnoreCase( needle ) || withoutStub.equalsIgnoreCase( needle )
                    || title.equalsIgnoreCase( needle + " (stubbed)" )
                    || needle.equalsIgnoreCase( title + " (stubbed)" ) ) {
                input.put( "lastReadHref", chapterHref( chapter ) );
                input.put( "lastReadLabel", metadata( title.isBlank() ? needle : title ) );
                return;
            }
        }
        input.put( "lastReadLabel", metadata( needle + " (not in this EPUB)" ) );
    }

    static String stripStubbedSuffix( String title ) {
        String value = title == null ? "" : title.strip();
        String suffix = " (stubbed)";
        if ( value.length() > suffix.length() && value.toLowerCase().endsWith( suffix ) ) {
            return value.substring( 0, value.length() - suffix.length() ).strip();
        }
        return value;
    }

    private String createCopyright( String title, String author ) {
        Map<String, Object> input = new HashMap<>();
        input.put( "title", metadata( title ) );
        input.put( "author", metadata( author ) );
        return templateCreation.createString( input, "copyright.ftl" );
    }

    private static String blankToEmpty( String value ) {
        return value == null ? "" : value;
    }

    private static String metadata( String value ) {
        return XmlChars.stripIllegal( blankToEmpty( value ) );
    }

    private String createContainerXml() {
        Map<String, Object> input = new HashMap<>();
        return templateCreation.createString( input, "container.ftl" );
    }

    String chapterHref( Chapter chapter ) {
        if ( contentLayout.perChapter() ) {
            return chapterFileName( chapter );
        }
        return "content.xhtml#" + chapterAnchor( chapter );
    }

    static String chapterFileName( Chapter chapter ) {
        return chapterAnchor( chapter ) + ".xhtml";
    }

    static String chapterAnchor( Chapter chapter ) {
        int volume = chapter.getVolumeSequence() == null || chapter.getVolumeSequence() < 0 ? 1
                : chapter.getVolumeSequence();
        int sequence = chapter.getChapterSequence() == null ? 1 : chapter.getChapterSequence();
        return "chapter_" + volume + "_" + sequence;
    }

    /**
     * Fill missing volume/chapter sequences so FreeMarker anchors stay unique within this EPUB.
     */
    static void assignMissingSequences( List<Chapter> chapters ) {
        Integer currentVolume = null;
        int seq = 0;
        int index = 0;
        for ( Chapter chapter : chapters ) {
            Integer rawVolume = chapter.getVolumeSequence();
            int volume = rawVolume == null || rawVolume < 0 ? 1 : rawVolume;
            if ( rawVolume == null || rawVolume < 0 ) {
                LOGGER.warn( "createdAt={} Rewriting missing or negative volumeSequence {} to 1",
                        DateTimeFormatter.ISO_INSTANT.format( Instant.now() ), rawVolume );
            }
            chapter.setVolumeSequence( volume );
            if ( chapter.getChapterSequence() == null ) {
                if ( currentVolume == null || volume != currentVolume ) {
                    currentVolume = volume;
                    seq = 1;
                } else {
                    seq++;
                }
                chapter.setChapterSequence( seq );
            } else {
                currentVolume = volume;
                seq = chapter.getChapterSequence();
            }
            if ( hasDuplicateSequence( chapters, index, volume, chapter.getChapterSequence() ) ) {
                chapter.setChapterSequence( index + 1 );
                seq = index + 1;
            }
            index++;
        }
    }

    private static boolean hasDuplicateSequence( List<Chapter> chapters, int index, int volume, Integer sequence ) {
        for ( int i = 0; i < index; i++ ) {
            Chapter prior = chapters.get( i );
            int priorVolume = prior.getVolumeSequence() == null || prior.getVolumeSequence() < 0 ? 1
                    : prior.getVolumeSequence();
            if ( priorVolume == volume && Objects.equals( prior.getChapterSequence(), sequence ) ) {
                return true;
            }
        }
        return false;
    }
}
