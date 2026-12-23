package org.webnerdbot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.webnerdbot.generator.ContentLayout;

@ConfigurationProperties(prefix = "epub.generator")
public class GeneratorProperties {

    /**
     * {@code single} (default) writes one {@code content.xhtml}. {@code per-chapter} writes one XHTML per chapter.
     */
    private String contentLayout = ContentLayout.SINGLE.token();

    public String getContentLayout() {
        return contentLayout;
    }

    public void setContentLayout( String contentLayout ) {
        this.contentLayout = contentLayout;
    }

    public ContentLayout resolvedContentLayout() {
        return ContentLayout.parse( contentLayout );
    }
}
