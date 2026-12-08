package org.webnerdbot.web;

public class BookNotFoundException extends RuntimeException {

    public BookNotFoundException( String bookId ) {
        super( "Generate snapshot not found: " + bookId );
    }
}
