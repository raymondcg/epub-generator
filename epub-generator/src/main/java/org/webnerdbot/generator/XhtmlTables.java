package org.webnerdbot.generator;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/**
 * Turns a crawled HTML {@code
 *
<table>
 * } island into XHTML that EpubCheck can parse.
 */
final class XhtmlTables {

    private XhtmlTables() {
    }

    static String toXhtml( String tableHtml ) {
        if ( tableHtml == null || tableHtml.isBlank() ) {
            return "";
        }
        String stripped = XmlChars.stripIllegal( tableHtml );
        Document doc = Jsoup.parseBodyFragment( stripped );
        doc.outputSettings().syntax( Document.OutputSettings.Syntax.xml ).prettyPrint( false )
                .charset( StandardCharsets.UTF_8 );
        Element table = doc.selectFirst( "table" );
        if ( table != null ) {
            repairLists( table );
        }
        String xhtml = table == null ? stripped : table.outerHtml();
        xhtml = xhtml.replace( "&nbsp;", "&#160;" ).replace( "\u00A0", "&#160;" );
        return XmlChars.stripIllegal( xhtml );
    }

    /**
     * Replace each outermost {@code
     *
    <table>
     * …
     *
    </table>
     * } island with {@code markerPrefix + index + "__"}, keeping nested tables inside the outer island.
     */
    static String extractOutermostTables( String body, List<String> tables, String markerPrefix ) {
        if ( body == null || body.isEmpty() || tables == null || markerPrefix == null ) {
            return body;
        }
        String lower = body.toLowerCase( Locale.ROOT );
        StringBuilder out = new StringBuilder( body.length() );
        int cursor = 0;
        while ( cursor < body.length() ) {
            int start = indexOfTableOpen( lower, cursor );
            if ( start < 0 ) {
                out.append( body, cursor, body.length() );
                break;
            }
            out.append( body, cursor, start );
            int end = findMatchingTableEnd( lower, start );
            if ( end < 0 ) {
                out.append( body, start, body.length() );
                break;
            }
            String marker = markerPrefix + tables.size() + "__";
            tables.add( body.substring( start, end ) );
            out.append( marker );
            cursor = end;
        }
        return out.toString();
    }

    /**
     * XHTML {@code ul}/{@code ol} may contain only {@code li} (plus unused {@code script}/{@code template}). Move
     * nested lists into a neighbouring {@code li} and wrap other illegal children.
     */
    static void repairLists( Element root ) {
        if ( root == null ) {
            return;
        }
        for ( Element list : root.select( "ul, ol" ) ) {
            repairListChildren( list );
        }
    }

    private static void repairListChildren( Element list ) {
        Element lastLi = null;
        List<Node> children = new ArrayList<>( list.childNodes() );
        for ( Node child : children ) {
            if ( child instanceof Element element ) {
                String tag = element.normalName();
                if ( "li".equals( tag ) ) {
                    lastLi = element;
                } else if ( "script".equals( tag ) || "template".equals( tag ) ) {
                    continue;
                } else if ( "ul".equals( tag ) || "ol".equals( tag ) ) {
                    lastLi = ensureListItem( lastLi, element );
                    element.remove();
                    lastLi.appendChild( element );
                } else {
                    lastLi = wrapInListItem( element );
                }
            } else if ( child instanceof TextNode text && !text.isBlank() ) {
                lastLi = wrapInListItem( text );
            }
        }
    }

    private static Element ensureListItem( Element lastLi, Element nestedList ) {
        if ( lastLi != null ) {
            return lastLi;
        }
        Element created = new Element( "li" );
        nestedList.before( created );
        return created;
    }

    private static Element wrapInListItem( Node child ) {
        Element item = new Element( "li" );
        child.replaceWith( item );
        item.appendChild( child );
        return item;
    }

    private static int findMatchingTableEnd( String lower, int start ) {
        int depth = 0;
        int pos = start;
        while ( pos < lower.length() ) {
            int open = indexOfTableOpen( lower, pos );
            int close = indexOfTableClose( lower, pos );
            if ( close < 0 ) {
                return -1;
            }
            if ( open >= 0 && open < close ) {
                depth++;
                int tagEnd = lower.indexOf( '>', open );
                if ( tagEnd < 0 ) {
                    return -1;
                }
                pos = tagEnd + 1;
            } else {
                depth--;
                int tagEnd = lower.indexOf( '>', close );
                if ( tagEnd < 0 ) {
                    return -1;
                }
                pos = tagEnd + 1;
                if ( depth == 0 ) {
                    return pos;
                }
            }
        }
        return -1;
    }

    private static int indexOfTableOpen( String lower, int from ) {
        int index = from;
        while ( index < lower.length() ) {
            int at = lower.indexOf( "<table", index );
            if ( at < 0 ) {
                return -1;
            }
            int after = at + 6;
            if ( after >= lower.length() ) {
                return -1;
            }
            char next = lower.charAt( after );
            if ( next == '>' || next == '/' || Character.isWhitespace( next ) ) {
                return at;
            }
            index = after;
        }
        return -1;
    }

    private static int indexOfTableClose( String lower, int from ) {
        int index = from;
        while ( index < lower.length() ) {
            int at = lower.indexOf( "</table", index );
            if ( at < 0 ) {
                return -1;
            }
            int after = at + 7;
            if ( after >= lower.length() ) {
                return -1;
            }
            char next = lower.charAt( after );
            if ( next == '>' || Character.isWhitespace( next ) ) {
                return at;
            }
            index = after;
        }
        return -1;
    }
}
