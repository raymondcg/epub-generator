package org.webnerdbot.book;

import java.io.IOException;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.webnerdbot.model.Book;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Reads book JSON from shared Redis (temp generate volumes first, then canonical keys).
 */
@Service
public class BookCacheReader {

    static final String BOOK_KEY_PREFIX = "book:";
    static final String TEMP_BOOK_KEY_PREFIX = "book:temp:";
    private static final Pattern TEMP_STYLE_ID = Pattern.compile( ".*__(?:v\\d+|gen)$" );

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public BookCacheReader( StringRedisTemplate redisTemplate, ObjectMapper objectMapper ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public Optional<Book> findById( String bookId ) {
        if ( bookId == null || bookId.isBlank() ) {
            return Optional.empty();
        }
        Optional<Book> temp = read( TEMP_BOOK_KEY_PREFIX + bookId );
        if ( temp.isPresent() ) {
            return temp;
        }
        // Temp-style ids must not silently fall back to canonical book JSON.
        if ( isTempStyleId( bookId ) ) {
            return Optional.empty();
        }
        return read( BOOK_KEY_PREFIX + bookId );
    }

    static boolean isTempStyleId( String bookId ) {
        return TEMP_STYLE_ID.matcher( bookId ).matches();
    }

    private Optional<Book> read( String key ) {
        String json = redisTemplate.opsForValue().get( key );
        if ( json == null || json.isBlank() ) {
            return Optional.empty();
        }
        try {
            return Optional.of( objectMapper.readValue( json, Book.class ) );
        } catch ( IOException e ) {
            throw new IllegalStateException( "Failed to deserialize book from Redis key " + key, e );
        }
    }
}
