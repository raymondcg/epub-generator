package org.webnerdbot.generator;

import java.nio.charset.StandardCharsets;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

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
        String xhtml = table == null ? stripped : table.outerHtml();
        xhtml = xhtml.replace( "&nbsp;", "&#160;" ).replace( "\u00A0", "&#160;" );
        return XmlChars.stripIllegal( xhtml );
    }
}
