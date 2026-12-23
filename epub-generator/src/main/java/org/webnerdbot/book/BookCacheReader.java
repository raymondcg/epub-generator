package org.webnerdbot.book;

import java.io.IOException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.webnerdbot.metrics.GeneratorMetrics;
import org.webnerdbot.model.Book;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Loads the generate snapshot for a book id. Missing snapshots fail closed, including temp ids ({@code __v*},
 * {@code __gen}, {@code __vN_pK}). There is no canonical book fallback.
 */
@Service
public class BookCacheReader {

    private final SnapshotPayloadSource snapshotPayloadSource;
    private final ObjectMapper objectMapper;
    private final GeneratorMetrics generatorMetrics;

    public BookCacheReader( SnapshotPayloadSource snapshotPayloadSource, ObjectMapper objectMapper ) {
        this( snapshotPayloadSource, objectMapper, GeneratorMetrics.noop() );
    }

    @Autowired
    public BookCacheReader( SnapshotPayloadSource snapshotPayloadSource, ObjectMapper objectMapper,
            GeneratorMetrics generatorMetrics ) {
        this.snapshotPayloadSource = snapshotPayloadSource;
        this.objectMapper = objectMapper;
        this.generatorMetrics = generatorMetrics == null ? GeneratorMetrics.noop() : generatorMetrics;
    }

    /**
     * @param bookId
     *            snapshot key passed by the orchestrator
     * @return book when a snapshot row exists
     */
    public Optional<Book> findById( String bookId ) {
        if ( bookId == null || bookId.isBlank() ) {
            return Optional.empty();
        }
        long startedNs = generatorMetrics.start();
        try {
            String json = snapshotPayloadSource.findPayload( bookId );
            if ( json == null || json.isBlank() ) {
                return Optional.empty();
            }
            try {
                return Optional.of( objectMapper.readValue( json, Book.class ) );
            } catch ( IOException ex ) {
                throw new IllegalStateException( "Failed to deserialize generate snapshot " + bookId, ex );
            }
        } finally {
            generatorMetrics.record( "snapshot", startedNs );
        }
    }

    /**
     * @param bookId
     *            id to classify
     * @return true for split-volume and single-book generate ids
     */
    static boolean isTempStyleId( String bookId ) {
        return bookId != null && ( bookId.contains( "__v" ) || bookId.endsWith( "__gen" ) );
    }
}
