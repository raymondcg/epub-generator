package org.webnerdbot.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.webnerdbot.Application;
import org.webnerdbot.model.Book;
import org.webnerdbot.model.BookMapper;

@SpringBootTest(classes = Application.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "epub.generator.content-layout=per-chapter")
public class GeneratorPerChapterLayoutTest {

    @Autowired
    private GeneratorService generatorService;

    private final BookMapper bookMapper = new BookMapper();

    @DisplayName("per-chapter layout writes one XHTML file per chapter")
    @Test
    public void perChapterLayoutWritesSeparateChapterFiles() throws Exception {
        Book book = loadSampleBook();
        book.setCurrentChapter( book.getChapters().get( 0 ).getTitle() );

        GenerationResult result = generatorService.generateEpub( book, loadSampleCover() );
        assertReportClean( result.report() );

        assertTrue( epubContainsEntry( result.epubBytes(), "OEBPS/chapter_1_1.xhtml" ) );
        assertFalse( epubContainsEntry( result.epubBytes(), "OEBPS/content.xhtml" ) );
        String toc = readEpubEntry( result.epubBytes(), "OEBPS/toc.xhtml" );
        assertTrue( toc.contains( "chapter_1_1.xhtml" ) );
        assertFalse( toc.contains( "content.xhtml#chapter_1_1" ) );
        String preface = readEpubEntry( result.epubBytes(), "OEBPS/preface_001.xhtml" );
        assertTrue( preface.contains( "chapter_1_1.xhtml" ) );
        String opf = readEpubEntry( result.epubBytes(), "OEBPS/content.opf" );
        assertTrue( opf.contains( "href=\"chapter_1_1.xhtml\"" ) );
        assertFalse( opf.contains( "href=\"content.xhtml\"" ) );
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
