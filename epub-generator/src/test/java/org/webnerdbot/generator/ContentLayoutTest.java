package org.webnerdbot.generator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ContentLayoutTest {

    @Test
    void defaultsAndParsesKnownTokens() {
        assertEquals( ContentLayout.PER_CHAPTER, ContentLayout.parse( null ) );
        assertEquals( ContentLayout.PER_CHAPTER, ContentLayout.parse( " " ) );
        assertEquals( ContentLayout.SINGLE, ContentLayout.parse( "single" ) );
        assertEquals( ContentLayout.PER_CHAPTER, ContentLayout.parse( "per-chapter" ) );
        assertEquals( ContentLayout.PER_CHAPTER, ContentLayout.parse( "PER_CHAPTER" ) );
    }

    @Test
    void rejectsUnknownLayout() {
        assertThrows( IllegalArgumentException.class, () -> ContentLayout.parse( "split" ) );
    }
}
