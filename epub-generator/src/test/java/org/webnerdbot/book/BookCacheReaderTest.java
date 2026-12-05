package org.webnerdbot.book;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.webnerdbot.model.Book;

import com.fasterxml.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class BookCacheReaderTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private BookCacheReader reader;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @BeforeEach
    void setUp() {
        when( redisTemplate.opsForValue() ).thenReturn( valueOperations );
        reader = new BookCacheReader( redisTemplate, objectMapper );
    }

    @Test
    void tempStyleIdDoesNotFallBackToCanonical() {
        String tempId = "ancientgodlymonarch__gen";
        when( valueOperations.get( "book:temp:" + tempId ) ).thenReturn( null );

        assertTrue( reader.findById( tempId ).isEmpty() );
    }

    @Test
    void prefersTempOverCanonical() throws Exception {
        String id = "ancientgodlymonarch__v1";
        when( valueOperations.get( "book:temp:" + id ) )
                .thenReturn( objectMapper.writeValueAsString( sampleBook( id ) ) );

        Optional<Book> found = reader.findById( id );
        assertTrue( found.isPresent() );
        assertEquals( id, found.get().getId() );
    }

    @Test
    void canonicalIdFallsBackWhenTempMissing() throws Exception {
        String id = "ancientgodlymonarch";
        when( valueOperations.get( "book:temp:" + id ) ).thenReturn( null );
        when( valueOperations.get( "book:" + id ) )
                .thenReturn( objectMapper.writeValueAsString( sampleBook( id ) ) );

        Optional<Book> found = reader.findById( id );
        assertTrue( found.isPresent() );
        assertEquals( id, found.get().getId() );
    }

    private static Book sampleBook( String id ) {
        Book book = new Book();
        book.setId( id );
        book.setTitle( "Sample" );
        return book;
    }
}
