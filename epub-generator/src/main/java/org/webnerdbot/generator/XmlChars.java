package org.webnerdbot.generator;

/**
 * XML 1.0 character checks used as a last defense before writing XHTML.
 */
final class XmlChars {

    private XmlChars() {
    }

    /**
     * Strip C0 controls except tab/LF/CR, U+FFFE, U+FFFF, and unpaired surrogates.
     */
    static String stripIllegal( String value ) {
        if ( value == null || value.isEmpty() ) {
            return value;
        }
        StringBuilder out = new StringBuilder( value.length() );
        for ( int i = 0; i < value.length(); ) {
            int cp = value.codePointAt( i );
            i += Character.charCount( cp );
            if ( isIllegal( cp ) ) {
                continue;
            }
            out.appendCodePoint( cp );
        }
        return out.toString();
    }

    static boolean isIllegal( int cp ) {
        if ( cp == 0x9 || cp == 0xA || cp == 0xD ) {
            return false;
        }
        if ( cp < 0x20 || cp == 0xFFFE || cp == 0xFFFF ) {
            return true;
        }
        return cp >= 0xD800 && cp <= 0xDFFF;
    }
}
