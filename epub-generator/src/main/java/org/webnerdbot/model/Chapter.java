package org.webnerdbot.model;

import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

@JsonIgnoreProperties(ignoreUnknown = true)
public class Chapter implements Comparable<Chapter> {

    private String id;

    @JsonDeserialize(using = LenientIntegerDeserializer.class)
    private Integer volumeSequence = 1;

    @JsonAlias("chapterNumber")
    @JsonDeserialize(using = LenientIntegerDeserializer.class)
    private Integer chapterSequence;

    @JsonProperty("chapterTitle")
    private String title;

    private String body = "";
    private String url;
    private String contentHash;
    private boolean update;
    private boolean sourceUnavailable;

    public Chapter() {
        super();
    }

    public String getId() {
        return id;
    }

    public void setId( String id ) {
        this.id = id;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl( String url ) {
        this.url = url;
    }

    public Integer getVolumeSequence() {
        return volumeSequence;
    }

    public void setVolumeSequence( Integer volumeSequence ) {
        this.volumeSequence = volumeSequence;
    }

    public Integer getChapterSequence() {
        return chapterSequence;
    }

    public void setChapterSequence( Integer chapterSequence ) {
        this.chapterSequence = chapterSequence;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle( String title ) {
        this.title = title;
    }

    public String getBody() {
        return body;
    }

    public void setBody( String body ) {
        this.body = body;
    }

    public String getContentHash() {
        return contentHash;
    }

    public void setContentHash( String contentHash ) {
        this.contentHash = contentHash;
    }

    public boolean isUpdate() {
        return update;
    }

    public void setUpdate( boolean update ) {
        this.update = update;
    }

    public boolean isSourceUnavailable() {
        return sourceUnavailable;
    }

    public void setSourceUnavailable( boolean sourceUnavailable ) {
        this.sourceUnavailable = sourceUnavailable;
    }

    @Override
    public int hashCode() {
        return Objects.hash( body, chapterSequence, contentHash, id, sourceUnavailable, title, update, url,
                volumeSequence );
    }

    @Override
    public boolean equals( Object obj ) {
        if ( this == obj ) {
            return true;
        }
        if ( obj == null || getClass() != obj.getClass() ) {
            return false;
        }
        Chapter other = (Chapter) obj;
        return Objects.equals( body, other.body ) && Objects.equals( chapterSequence, other.chapterSequence )
                && Objects.equals( contentHash, other.contentHash ) && Objects.equals( id, other.id )
                && sourceUnavailable == other.sourceUnavailable && Objects.equals( title, other.title )
                && update == other.update && Objects.equals( url, other.url )
                && Objects.equals( volumeSequence, other.volumeSequence );
    }

    @Override
    public String toString() {
        return "Chapter [id=" + id + ", volumeSequence=" + volumeSequence + ", chapterSequence=" + chapterSequence
                + ", title=" + title + "]";
    }

    @Override
    public int compareTo( Chapter otherChapter ) {
        int volumeCompare = Integer.compare( volumeOrDefault( this.volumeSequence ),
                volumeOrDefault( otherChapter.volumeSequence ) );
        if ( volumeCompare != 0 ) {
            return volumeCompare;
        }
        return Integer.compare( sequenceOrMax( this.chapterSequence ), sequenceOrMax( otherChapter.chapterSequence ) );
    }

    private static int volumeOrDefault( Integer volume ) {
        return volume == null || volume < 0 ? 1 : volume;
    }

    private static int sequenceOrMax( Integer sequence ) {
        return sequence == null ? Integer.MAX_VALUE : sequence;
    }
}
