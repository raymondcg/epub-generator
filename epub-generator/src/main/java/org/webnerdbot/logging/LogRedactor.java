package org.webnerdbot.logging;

/**
 * Redacts TRACE dumps so bodies, secrets, and binary payloads stay out of logs.
 */
public final class LogRedactor {

    private static final int MAX_CHARS = 200;

    private LogRedactor() {
    }

    /**
     * @param value
     *            argument or return value
     * @return safe rendering
     */
    public static String render( Object value ) {
        if ( value == null ) {
            return "null";
        }
        if ( value instanceof byte[] bytes ) {
            return "byte[" + bytes.length + "]";
        }
        String text = String.valueOf( value );
        String lower = text.toLowerCase();
        if ( lower.contains( "password" ) || lower.contains( "token=" ) || lower.contains( "<html" )
                || lower.contains( "<table" ) ) {
            return "[redacted]";
        }
        if ( text.length() > MAX_CHARS ) {
            return text.substring( 0, MAX_CHARS ) + "…";
        }
        return text;
    }

    /**
     * @param args
     *            method arguments
     * @return comma-separated redacted args
     */
    public static String renderArgs( Object[] args ) {
        if ( args == null || args.length == 0 ) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for ( int i = 0; i < args.length; i++ ) {
            if ( i > 0 ) {
                out.append( ", " );
            }
            out.append( render( args[i] ) );
        }
        return out.toString();
    }
}
