package org.webnerdbot.generator;

/**
 * EPUB chapter packaging. Default {@link #SINGLE} writes one {@code content.xhtml}; {@link #PER_CHAPTER} writes one
 * XHTML file per chapter.
 */
public enum ContentLayout {

    SINGLE("single"), PER_CHAPTER("per-chapter");

    private final String token;

    ContentLayout( String token ) {
        this.token = token;
    }

    public String token() {
        return token;
    }

    public boolean perChapter() {
        return this == PER_CHAPTER;
    }

    public static ContentLayout parse( String raw ) {
        if ( raw == null || raw.isBlank() ) {
            return SINGLE;
        }
        String normalized = raw.trim().toLowerCase();
        if ( SINGLE.token.equals( normalized ) ) {
            return SINGLE;
        }
        if ( PER_CHAPTER.token.equals( normalized ) || "per_chapter".equals( normalized ) ) {
            return PER_CHAPTER;
        }
        throw new IllegalArgumentException(
                "EPUB_GENERATOR_CONTENT_LAYOUT must be single or per-chapter, got: " + raw );
    }
}
