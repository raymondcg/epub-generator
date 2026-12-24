package org.webnerdbot.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.webnerdbot.Application;
import org.webnerdbot.model.Book;
import org.webnerdbot.model.BookMapper;
import org.webnerdbot.model.Chapter;

@SpringBootTest(classes = Application.class)
@ActiveProfiles("test")
public class GeneratorTest {

    @Autowired
    private GeneratorService generatorService;

    @Autowired
    private CustomReportStore customReportStore;

    private final BookMapper bookMapper = new BookMapper();

    @BeforeEach
    void clearReports() {
        customReportStore.clear();
    }

    @DisplayName("generateEpub happy path produces a valid in-memory EPUB")
    @Test
    public void generateHappyPath() throws Exception {
        Book book = loadSampleBook();
        byte[] cover = loadSampleCover();

        GenerationResult result = generatorService.generateEpub( book, cover );

        assertTrue( result.epubBytes().length > 100 );
        assertEquals( "Ancient_Godly_Monarch.epub", result.epubFileName() );
        assertReportClean( result.report() );

        String toc = readEpubEntry( result.epubBytes(), "OEBPS/toc.xhtml" );
        assertTrue( toc.contains( "chapter_1_1.xhtml" ) );
        assertFalse( toc.contains( "content.xhtml#chapter_1_1" ) );
        assertTrue( epubContainsEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" ) );
        assertFalse( epubContainsEntry( result.epubBytes(), "OEBPS/content.xhtml" ) );
        String content = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" );
        assertTrue( content.contains( "id=\"chapter_1_1\"" ) );

        assertTrue( epubContainsEntry( result.epubBytes(), "OEBPS/images/" + book.getBookIdString() + ".jpg" ) );
        assertTrue( customReportStore.get( book.getBookIdString() ).isPresent() );
    }

    @DisplayName("chapter sequences >= 1000 stay ungrouped in OPF id/href (EpubCheck NCName)")
    @Test
    public void highChapterSequenceKeepsComputerNumberFormat() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 ).setChapterSequence( 1001 );
        book.getChapters().get( 0 ).setVolumeSequence( 2 );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );

        String opf = readEpubEntry( result.epubBytes(), "OEBPS/content.opf" );
        assertTrue( opf.contains( "id=\"chapter_2_1001\"" ) );
        assertTrue( opf.contains( "idref=\"chapter_2_1001\"" ) );
        assertTrue( opf.contains( "href=\"chapter_2_1001.xhtml\"" ) );
        assertFalse( opf.contains( "chapter_2_1,001" ) );
        String toc = readEpubEntry( result.epubBytes(), "OEBPS/toc.xhtml" );
        assertTrue( toc.contains( "chapter_2_1001.xhtml" ) );
        assertFalse( toc.contains( "chapter_2_1,001" ) );
        String content = readEpubEntry( result.epubBytes(), "OEBPS/chapter_2_1001.xhtml" );
        assertTrue( content.contains( "id=\"chapter_2_1001\"" ) );
        assertFalse( content.contains( "chapter_2_1,001" ) );
    }

    @DisplayName("empty chapter bodies are skipped")
    @Test
    public void skipsEmptyChapterBodies() throws Exception {
        Book book = loadSampleBook();
        Chapter empty = new Chapter();
        empty.setId( "empty" );
        empty.setChapterSequence( 99 );
        empty.setVolumeSequence( 1 );
        empty.setTitle( "Empty" );
        empty.setBody( "" );
        book.getChapters().add( empty );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertFalse( epubContainsEntry( result.epubBytes(), "OEBPS/chapter_1_99.xhtml" ) );
        String toc = readEpubEntry( result.epubBytes(), "OEBPS/toc.xhtml" );
        assertFalse( toc.contains( "Empty" ) );
    }

    @DisplayName("table markup is emitted unescaped; prose stays escaped")
    @Test
    public void preservesTableMarkupInChapterXhtml() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 ).setBody( "Tom & Jerry\n<table><tr><td>Stat</td><td>10</td></tr></table>\nOutro" );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" );
        assertTrue( chapter.contains( "<table>" ) );
        assertTrue( chapter.contains( "<td>Stat</td>" ) );
        assertFalse( chapter.contains( "&lt;table" ) );
        assertTrue( chapter.contains( "Tom &amp; Jerry" ) );
        assertFalse( chapter.contains( "Tom & Jerry" ) );
        assertTrue( chapter.contains( "<p>Tom &amp; Jerry</p>" ) );
    }

    @DisplayName("last-read matches stubbed chapter titles from orchestrator")
    @Test
    public void lastReadMatchesStubbedTitle() throws Exception {
        Book book = loadSampleBook();
        String original = book.getChapters().get( 0 ).getTitle();
        book.setCurrentChapter( original );
        book.getChapters().get( 0 ).setTitle( original + " (stubbed)" );
        book.getChapters().get( 0 ).setSourceUnavailable( true );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        String preface = readEpubEntry( result.epubBytes(), "OEBPS/preface_001.xhtml" );
        assertTrue( preface.contains( "chapter_1_1.xhtml" ) );
        assertFalse( preface.contains( "(not in this EPUB)" ) );
        assertFalse( preface.contains( "Chapters without a body" ) );
    }

    @DisplayName("preface lists last-read and chapter progress counts")
    @Test
    public void prefaceIncludesProgress() throws Exception {
        Book book = loadSampleBook();
        book.setCurrentChapter( book.getChapters().get( 0 ).getTitle() );
        Chapter unavailable = new Chapter();
        unavailable.setVolumeSequence( 1 );
        unavailable.setChapterSequence( 50 );
        unavailable.setTitle( "Missing Source" );
        unavailable.setSourceUnavailable( true );
        unavailable.setBody(
                "This chapter is no longer available from the original source. Consider buying \"x\" on Amazon." );
        book.getChapters().add( unavailable );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        String preface = readEpubEntry( result.epubBytes(), "OEBPS/preface_001.xhtml" );
        assertTrue( preface.contains( "Reading progress" ) );
        assertTrue( preface.contains( "Last chapter read:" ) );
        assertTrue( preface.contains( "chapter_1_1.xhtml" ) );
        assertTrue( preface.contains( "Source unavailable (no body): 1" ) );
    }

    @DisplayName("book without id or title is rejected")
    @Test
    public void rejectsMissingBookId() {
        Book book = new Book();
        book.setTitle( null );
        assertThrows( IllegalArgumentException.class, () -> generatorService.generateEpub( book, new byte[] { 1 } ) );
    }

    @DisplayName("empty cover is rejected")
    @Test
    public void rejectsEmptyCover() throws Exception {
        Book book = loadSampleBook();
        assertThrows( IllegalArgumentException.class, () -> generatorService.generateEpub( book, new byte[0] ) );
    }

    @DisplayName("null optional metadata does not break FreeMarker templates")
    @Test
    public void toleratesNullOptionalMetadata() throws Exception {
        Book book = loadSampleBook();
        book.setAuthor( null );
        book.setTranslator( null );
        book.setEditor( null );
        book.setSubject( null );
        book.setDescription( null );
        book.getChapters().get( 0 ).setTitle( null );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertTrue( result.epubBytes().length > 100 );
        assertReportClean( result.report() );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" );
        assertTrue( chapter.contains( "Chapter 1" ) );
        String toc = readEpubEntry( result.epubBytes(), "OEBPS/toc.xhtml" );
        assertTrue( toc.contains( "Chapter 1" ) );
    }

    @DisplayName("illegal XML in metadata is stripped before EpubCheck")
    @Test
    public void stripsIllegalMetadataXmlChars() throws Exception {
        Book book = loadSampleBook();
        book.setTitle( "Title\u0001WithControl" );
        book.setAuthor( "Author\u0002Name" );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        String opf = readEpubEntry( result.epubBytes(), "OEBPS/content.opf" );
        assertFalse( opf.contains( "\u0001" ) );
        assertFalse( opf.contains( "\u0002" ) );
        assertTrue( opf.contains( "TitleWithControl" ) );
    }

    @DisplayName("volume 0 is kept in per-chapter filenames")
    @Test
    public void volumeZeroKeepsChapterZeroFile() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 ).setVolumeSequence( 0 );
        book.getChapters().get( 0 ).setChapterSequence( 1 );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        assertTrue( epubContainsEntry( result.epubBytes(), "OEBPS/chapter_0_1.xhtml" ) );
        assertFalse( epubContainsEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" ) );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_0_1.xhtml" );
        assertTrue( chapter.contains( "id=\"chapter_0_1\"" ) );
        String opf = readEpubEntry( result.epubBytes(), "OEBPS/content.opf" );
        assertTrue( opf.contains( "href=\"chapter_0_1.xhtml\"" ) );
    }

    @DisplayName("apostrophe snapshot id stores the report under the raw key")
    @Test
    public void apostropheSnapshotIdKeepsRawReportKey() throws Exception {
        Book book = loadSampleBook();
        book.setId( "asoldier'slife__gen" );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        assertEquals( "asoldier'slife__gen", result.report().getBookId() );
        assertTrue( customReportStore.get( "asoldier'slife__gen" ).isPresent() );
        assertTrue( customReportStore.get( "asoldier_slife__gen" ).isEmpty() );
        assertTrue( epubContainsEntry( result.epubBytes(), "OEBPS/images/asoldier_slife__gen.jpg" ) );
    }

    @DisplayName("blank chapter title uses Chapter {sequence} and stays EpubCheck-clean")
    @Test
    public void blankChapterTitleUsesFallback() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 ).setTitle( "  " );
        book.getChapters().get( 0 ).setChapterSequence( 7 );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_7.xhtml" );
        assertTrue( chapter.contains( "id=\"chapter_1_7\"" ) );
        assertTrue( chapter.contains( ">Chapter 7</h1>" ) );
        String toc = readEpubEntry( result.epubBytes(), "OEBPS/toc.xhtml" );
        assertTrue( toc.contains( ">Chapter 7</a>" ) );
    }

    @DisplayName("table HTML with br, hr, and nbsp is XHTML and EpubCheck-clean")
    @Test
    public void tableIslandsAreNormalizedToXhtml() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 )
                .setBody( "Intro\n<table><tr><td>a<br>b&nbsp;c</td></tr><tr><td><hr></td></tr></table>\nOutro" );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" );
        assertTrue( chapter.contains( "<table" ) );
        assertFalse( chapter.contains( "&nbsp;" ) );
        assertTrue( chapter.contains( "<br />" ) || chapter.contains( "<br/>" ) );
        assertTrue( chapter.contains( "<hr />" ) || chapter.contains( "<hr/>" ) );
        assertFalse( chapter.contains( "<p><table" ) );
    }

    @DisplayName("nested lists inside tables are repaired into li and stay EpubCheck-clean")
    @Test
    public void nestedTableListsAreRepairedForXhtml() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 ).setBody(
                "Intro\n<table><tr><td><ul><ul><li>Treat like high-power weapons.</li></ul></ul></td></tr></table>\nOutro" );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" );
        assertTrue( chapter.contains( "<table" ) );
        assertTrue( chapter.contains( "<li>" ) );
        assertFalse( chapter.contains( "<ul><ul>" ) );
        assertTrue( chapter.contains( "Treat like high-power weapons." ) );
        assertFalse( chapter.contains( "<p><table" ) );
    }

    @DisplayName("nested tables stay intact and EpubCheck-clean")
    @Test
    public void nestedTablesStayIntact() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 ).setBody(
                "Intro\n<table><tr><td><div><table><tr><td>Inner quote</td></tr></table></div><p>Outer cell</p></td></tr></table>\nOutro" );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" );
        assertTrue( chapter.contains( "Inner quote" ) );
        assertTrue( chapter.contains( "Outer cell" ) );
        assertTrue( chapter.contains( "<table" ) );
        assertFalse( chapter.contains( "&lt;table" ) );
        assertFalse( chapter.contains( "&lt;/table" ) );
        assertFalse( chapter.contains( "<p><table" ) );
    }

    @DisplayName("illegal XML characters in the body are stripped before EpubCheck")
    @Test
    public void illegalXmlCharactersAreStripped() throws Exception {
        Book book = loadSampleBook();
        book.getChapters().get( 0 ).setBody( "left\u000Bright&#xb;still\u000Cend" );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );
        String chapter = readEpubEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" );
        assertFalse( chapter.contains( "\u000B" ) );
        assertFalse( chapter.contains( "\u000C" ) );
        assertTrue( chapter.contains( "left" ) );
        assertTrue( chapter.contains( "end" ) );
    }

    @DisplayName("missing or negative volume is rewritten to 1")
    @Test
    public void rewritesMissingVolumeToOne() {
        Chapter missing = new Chapter();
        missing.setVolumeSequence( null );
        Chapter negative = new Chapter();
        negative.setVolumeSequence( -3 );
        GeneratorService.assignMissingSequences( java.util.List.of( missing, negative ) );
        assertEquals( 1, missing.getVolumeSequence() );
        assertEquals( 1, negative.getVolumeSequence() );
    }

    @DisplayName("report store keeps latest report per book id")
    @Test
    public void storesLatestReportPerBook() throws Exception {
        Book book = loadSampleBook();
        generatorService.generateEpub( book, loadSampleCover() );
        generatorService.generateEpub( book, loadSampleCover() );
        assertEquals( 1, customReportStore.getAll().size() );
    }

    private Book loadSampleBook() throws IOException {
        try (InputStream in = getClass().getResourceAsStream( "/generator/ancientgodlymonarch.json" )) {
            String json = IOUtils.toString( in, StandardCharsets.UTF_8 );
            return bookMapper.fromJson( json );
        }
    }

    private byte[] loadSampleCover() throws IOException {
        try (InputStream in = getClass().getResourceAsStream( "/generator/ancientgodlymonarch.jpg" )) {
            return IOUtils.toByteArray( in );
        }
    }

    private void assertReportClean( EpubCheckReportDto report ) {
        assertEquals( 0, report.getFatalErrorCount(), "fatal" );
        assertEquals( 0, report.getErrorCount(), "errors" );
    }

    private boolean epubContainsEntry( byte[] epubBytes, String entryName ) throws IOException {
        try (ZipInputStream zis = new ZipInputStream( new ByteArrayInputStream( epubBytes ) )) {
            ZipEntry entry;
            while ( ( entry = zis.getNextEntry() ) != null ) {
                if ( entryName.equals( entry.getName() ) ) {
                    return true;
                }
            }
        }
        return false;
    }

    private String readEpubEntry( byte[] epubBytes, String entryName ) throws IOException {
        try (ZipInputStream zis = new ZipInputStream( new ByteArrayInputStream( epubBytes ) )) {
            ZipEntry entry;
            while ( ( entry = zis.getNextEntry() ) != null ) {
                if ( entryName.equals( entry.getName() ) ) {
                    return IOUtils.toString( zis, StandardCharsets.UTF_8 );
                }
            }
        }
        throw new IllegalStateException( "Missing entry " + entryName );
    }
}
