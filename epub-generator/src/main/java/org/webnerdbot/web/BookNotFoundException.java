package org.webnerdbot.web;

public class BookNotFoundException extends RuntimeException {

    public BookNotFoundException( String bookId ) {
        super( "Book not found in Redis: " + bookId );
    }
}
