package org.webnerdbot.model;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

/**
 * Accepts JSON numbers or numeric strings for Integer fields; non-numeric strings become null.
 */
public class LenientIntegerDeserializer extends JsonDeserializer<Integer> {

    private static final Pattern LEADING_INT = Pattern.compile( "^(\\d+)" );

    @Override
    public Integer deserialize( JsonParser parser, DeserializationContext context ) throws IOException {
        JsonToken token = parser.currentToken();
        if ( token == JsonToken.VALUE_NUMBER_INT ) {
            return parser.getIntValue();
        }
        if ( token == JsonToken.VALUE_NUMBER_FLOAT ) {
            return parser.getIntValue();
        }
        if ( token == JsonToken.VALUE_STRING ) {
            String text = parser.getText();
            if ( text == null || text.isBlank() ) {
                return null;
            }
            String trimmed = text.strip();
            try {
                return Integer.valueOf( trimmed );
            } catch ( NumberFormatException ignored ) {
                Matcher matcher = LEADING_INT.matcher( trimmed );
                if ( matcher.find() ) {
                    return Integer.valueOf( matcher.group( 1 ) );
                }
                return null;
            }
        }
        if ( token == JsonToken.VALUE_NULL ) {
            return null;
        }
        return (Integer) context.handleUnexpectedToken( Integer.class, parser );
    }
}