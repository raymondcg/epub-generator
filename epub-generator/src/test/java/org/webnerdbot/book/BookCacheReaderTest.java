package org.webnerdbot.book;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.webnerdbot.model.Book;

import com.fasterxml.jackson.databind.ObjectMapper;

class BookCacheReaderTest {

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Test
    void should_returnEmpty_when_tempStyleSnapshotMissing() {
        BookCacheReader reader = reader( key -> null );

        assertThat( reader.findById( "ancientgodlymonarch__gen" ) ).isEmpty();
        assertThat( reader.findById( "ancientgodlymonarch__v1" ) ).isEmpty();
        assertThat( reader.findById( "ancientgodlymonarch__v2_p3" ) ).isEmpty();
        assertThat( BookCacheReader.isTempStyleId( "ancientgodlymonarch__v2_p3" ) ).isTrue();
        assertThat( BookCacheReader.isTempStyleId( "ancientgodlymonarch__gen" ) ).isTrue();
        assertThat( BookCacheReader.isTempStyleId( "ancientgodlymonarch" ) ).isFalse();
    }

    @Test
    void should_returnSnapshot_when_payloadPresent() throws Exception {
        Book sample = new Book();
        sample.setId( "ancientgodlymonarch__v1" );
        sample.setTitle( "SYNTHESIZED" );
        String json = objectMapper.writeValueAsString( sample );
        BookCacheReader reader = reader( key -> key.equals( sample.getId() ) ? json : null );

        Optional<Book> found = reader.findById( sample.getId() );

        assertThat( found ).isPresent();
        assertThat( found.orElseThrow().getId() ).isEqualTo( sample.getId() );
    }

    @Test
    void should_returnEmpty_when_plainIdHasNoSnapshot() {
        BookCacheReader reader = reader( key -> null );

        assertThat( reader.findById( "ancientgodlymonarch" ) ).isEmpty();
    }

    private BookCacheReader reader( SnapshotPayloadSource source ) {
        return new BookCacheReader( source, objectMapper );
    }
}
