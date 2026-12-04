package org.webnerdbot.generator;

/**
 * Sanitizes identifiers used in ZIP paths and Content-Disposition filenames.
 */
public final class PathTokens {

    private PathTokens() {
    }

    public static String safeToken( String raw, String fallback ) {
        String base = raw == null ? "" : raw.replace( '\\', '/' );
        int slash = base.lastIndexOf( '/' );
        if ( slash >= 0 ) {
            base = base.substring( slash + 1 );
        }
        base = base.replaceAll( "[^A-Za-z0-9._-]", "_" ).replaceAll( "^\\.+", "" );
        if ( base.isBlank() ) {
            base = fallback == null || fallback.isBlank() ? "book" : fallback;
        }
        return base.length() > 120 ? base.substring( 0, 120 ) : base;
    }

    public static String safeEpubFileName( String fileName, String fallbackBookId ) {
        String sanitized = fileName == null ? "" : fileName.replace( "\"", "" ).replace( "\r", "" ).replace( "\n", "" )
                .trim();
        String withoutExt = sanitized.toLowerCase().endsWith( ".epub" )
                ? sanitized.substring( 0, sanitized.length() - 5 )
                : sanitized;
        String token = safeToken( withoutExt, safeToken( fallbackBookId, "book" ) );
        return token + ".epub";
    }
}
