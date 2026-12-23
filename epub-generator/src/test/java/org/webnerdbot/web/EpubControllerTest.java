package org.webnerdbot.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.webnerdbot.book.BookCacheReader;
import org.webnerdbot.generator.CustomReportStore;
import org.webnerdbot.generator.EpubCheckReportDto;
import org.webnerdbot.generator.GenerationResult;
import org.webnerdbot.generator.GeneratorService;
import org.webnerdbot.metrics.GeneratorMetrics;
import org.webnerdbot.model.Book;

@WebMvcTest(controllers = EpubController.class)
@Import(ApiExceptionHandler.class)
public class EpubControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GeneratorService generatorService;

    @MockitoBean
    private CustomReportStore customReportStore;

    @MockitoBean
    private BookCacheReader bookCacheReader;

    @MockitoBean
    private GeneratorMetrics generatorMetrics;

    private static Book sampleBook() {
        Book book = new Book();
        book.setId( "ancientgodlymonarch" );
        book.setTitle( "Ancient Godly Monarch" );
        return book;
    }

    private static MockMultipartFile bookIdPart() {
        return new MockMultipartFile( "bookId", "", "text/plain", "ancientgodlymonarch".getBytes() );
    }

    private static MockMultipartFile coverPart() {
        return new MockMultipartFile( "cover", "cover.jpg", "image/jpeg",
                new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF } );
    }

    @DisplayName("POST generate returns epub bytes")
    @Test
    void generateHappyPath() throws Exception {
        when( bookCacheReader.findById( "ancientgodlymonarch" ) ).thenReturn( Optional.of( sampleBook() ) );
        EpubCheckReportDto report = new EpubCheckReportDto();
        report.setBookId( "ancientgodlymonarch" );
        byte[] epub = new byte[] { 0x50, 0x4B, 0x03, 0x04, 0x00 };
        when( generatorService.generateEpub( any( Book.class ), any( byte[].class ), nullable( String.class ) ) )
                .thenReturn( new GenerationResult( epub, "ancientgodlymonarch.epub", report ) );

        mockMvc.perform( multipart( "/api/v1/epub" ).file( bookIdPart() ).file( coverPart() ) )
                .andExpect( status().isOk() )
                .andExpect( content().contentType( MediaType.parseMediaType( "application/epub+zip" ) ) )
                .andExpect(
                        header().string( "Content-Disposition", "attachment; filename=\"ancientgodlymonarch.epub\"" ) )
                .andExpect( header().string( "X-EpubCheck-Valid", "true" ) )
                .andExpect( header().string( "X-EpubCheck-Fatal", "0" ) )
                .andExpect( header().string( "X-EpubCheck-Errors", "0" ) )
                .andExpect( header().string( "X-EpubCheck-Warnings", "0" ) ).andExpect( content().bytes( epub ) );
    }

    @DisplayName("POST sanitizes Content-Disposition filename")
    @Test
    void generateSanitizesFileName() throws Exception {
        when( bookCacheReader.findById( "ancientgodlymonarch" ) ).thenReturn( Optional.of( sampleBook() ) );
        EpubCheckReportDto report = new EpubCheckReportDto();
        report.setBookId( "x" );
        byte[] epub = new byte[] { 0x50, 0x4B };
        when( generatorService.generateEpub( any( Book.class ), any( byte[].class ), nullable( String.class ) ) )
                .thenReturn( new GenerationResult( epub, "bad\"name\r\n.epub", report ) );

        mockMvc.perform( multipart( "/api/v1/epub" ).file( bookIdPart() ).file( coverPart() ) )
                .andExpect( status().isOk() )
                .andExpect( header().string( "Content-Disposition", "attachment; filename=\"badname.epub\"" ) );
    }

    @DisplayName("POST unsupported cover type returns 400")
    @Test
    void generateUnsupportedCover() throws Exception {
        when( bookCacheReader.findById( "ancientgodlymonarch" ) ).thenReturn( Optional.of( sampleBook() ) );
        when( generatorService.generateEpub( any( Book.class ), any( byte[].class ), nullable( String.class ) ) )
                .thenThrow( new IllegalArgumentException( "Unsupported cover image type; use JPEG or PNG" ) );

        MockMultipartFile cover = new MockMultipartFile( "cover", "cover.gif", "image/gif", new byte[] { 1, 2, 3 } );
        mockMvc.perform( multipart( "/api/v1/epub" ).file( bookIdPart() ).file( cover ) )
                .andExpect( status().isBadRequest() )
                .andExpect( jsonPath( "$.error" ).value( "Unsupported cover image type; use JPEG or PNG" ) );
    }

    @DisplayName("POST without cover returns 400")
    @Test
    void generateMissingCover() throws Exception {
        mockMvc.perform( multipart( "/api/v1/epub" ).file( bookIdPart() ) ).andExpect( status().isBadRequest() );
    }

    @DisplayName("POST without bookId returns 400")
    @Test
    void generateMissingBookId() throws Exception {
        mockMvc.perform( multipart( "/api/v1/epub" ).file( coverPart() ) ).andExpect( status().isBadRequest() );
    }

    @DisplayName("POST unknown bookId returns 404")
    @Test
    void generateUnknownBookId() throws Exception {
        when( bookCacheReader.findById( "ancientgodlymonarch" ) ).thenReturn( Optional.empty() );
        mockMvc.perform( multipart( "/api/v1/epub" ).file( bookIdPart() ).file( coverPart() ) )
                .andExpect( status().isNotFound() ).andExpect( jsonPath( "$.error" ).exists() );
    }

    @DisplayName("POST maps generation failure to 500")
    @Test
    void generateServerError() throws Exception {
        when( bookCacheReader.findById( "ancientgodlymonarch" ) ).thenReturn( Optional.of( sampleBook() ) );
        when( generatorService.generateEpub( any( Book.class ), any( byte[].class ), nullable( String.class ) ) )
                .thenThrow( new RuntimeException( "boom" ) );
        mockMvc.perform( multipart( "/api/v1/epub" ).file( bookIdPart() ).file( coverPart() ) )
                .andExpect( status().isInternalServerError() )
                .andExpect( jsonPath( "$.error" ).value( "Internal server error" ) );
    }

    @DisplayName("Max upload size maps to 413")
    @Test
    void maxUploadReturns413() {
        ApiExceptionHandler handler = new ApiExceptionHandler();
        ResponseEntity<Map<String, String>> response = handler
                .handleMaxUpload( new MaxUploadSizeExceededException( 1024 ) );
        assertEquals( HttpStatus.PAYLOAD_TOO_LARGE, response.getStatusCode() );
        assertEquals( "Upload exceeds configured max size", response.getBody().get( "error" ) );
    }

    @DisplayName("Generation IllegalStateException returns the failure message")
    @Test
    void generationFailureReturnsMessage() {
        ApiExceptionHandler handler = new ApiExceptionHandler();
        ResponseEntity<Map<String, String>> response = handler
                .handleGenerationFailure( new IllegalStateException( "Error processing template bookopf.ftl" ) );
        assertEquals( HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode() );
        assertEquals( "Error processing template bookopf.ftl", response.getBody().get( "error" ) );
    }

    @DisplayName("GET reports without bookId returns list")
    @Test
    void reportsList() throws Exception {
        EpubCheckReportDto dto = new EpubCheckReportDto();
        dto.setBookId( "ancientgodlymonarch" );
        when( customReportStore.getAll() ).thenReturn( List.of( dto ) );
        mockMvc.perform( get( "/api/v1/epub/reports" ) ).andExpect( status().isOk() )
                .andExpect( jsonPath( "$[0].bookId" ).value( "ancientgodlymonarch" ) );
    }

    @DisplayName("GET report by bookId returns single report")
    @Test
    void reportById() throws Exception {
        EpubCheckReportDto dto = new EpubCheckReportDto();
        dto.setBookId( "ancientgodlymonarch" );
        when( customReportStore.get( eq( "ancientgodlymonarch" ) ) ).thenReturn( Optional.of( dto ) );
        mockMvc.perform( get( "/api/v1/epub/reports" ).param( "bookId", "ancientgodlymonarch" ) )
                .andExpect( status().isOk() ).andExpect( jsonPath( "$.bookId" ).value( "ancientgodlymonarch" ) );
    }

    @DisplayName("GET unknown bookId returns 404")
    @Test
    void reportUnknown() throws Exception {
        when( customReportStore.get( eq( "missing" ) ) ).thenReturn( Optional.empty() );
        mockMvc.perform( get( "/api/v1/epub/reports" ).param( "bookId", "missing" ) )
                .andExpect( status().isNotFound() );
    }

    @DisplayName("GET report by apostrophe bookId uses the raw snapshot key")
    @Test
    void reportByApostropheId() throws Exception {
        EpubCheckReportDto dto = new EpubCheckReportDto();
        dto.setBookId( "asoldier'slife__gen" );
        when( customReportStore.get( eq( "asoldier'slife__gen" ) ) ).thenReturn( Optional.of( dto ) );
        mockMvc.perform( get( "/api/v1/epub/reports" ).param( "bookId", "asoldier'slife__gen" ) )
                .andExpect( status().isOk() ).andExpect( jsonPath( "$.bookId" ).value( "asoldier'slife__gen" ) );
    }
}
