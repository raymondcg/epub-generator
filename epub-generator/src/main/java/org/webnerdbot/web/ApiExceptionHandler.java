package org.webnerdbot.web;

import java.io.UncheckedIOException;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LogManager.getLogger( ApiExceptionHandler.class );

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest( IllegalArgumentException ex ) {
        String message = ex.getMessage() == null ? "Bad request" : ex.getMessage();
        return ResponseEntity.status( HttpStatus.BAD_REQUEST ).body( Map.of( "error", message ) );
    }

    @ExceptionHandler(BookNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleBookNotFound( BookNotFoundException ex ) {
        String message = ex.getMessage() == null ? "Book not found" : ex.getMessage();
        return ResponseEntity.status( HttpStatus.NOT_FOUND ).body( Map.of( "error", message ) );
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<Map<String, String>> handleMissingPart( MissingServletRequestPartException ex ) {
        return ResponseEntity.status( HttpStatus.BAD_REQUEST )
                .body( Map.of( "error", "Missing required part: " + ex.getRequestPartName() ) );
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUpload( MaxUploadSizeExceededException ex ) {
        return ResponseEntity.status( HttpStatus.PAYLOAD_TOO_LARGE )
                .body( Map.of( "error", "Upload exceeds configured max size" ) );
    }

    @ExceptionHandler({ UncheckedIOException.class, IllegalStateException.class })
    public ResponseEntity<Map<String, String>> handleGenerationFailure( Exception ex ) {
        LOGGER.error( "Generation failed", ex );
        String message = ex.getMessage() == null || ex.getMessage().isBlank() ? "Internal server error"
                : ex.getMessage();
        return ResponseEntity.status( HttpStatus.INTERNAL_SERVER_ERROR ).body( Map.of( "error", message ) );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleServerError( Exception ex ) {
        LOGGER.error( "Unhandled error during request", ex );
        return ResponseEntity.status( HttpStatus.INTERNAL_SERVER_ERROR )
                .body( Map.of( "error", "Internal server error" ) );
    }
}
