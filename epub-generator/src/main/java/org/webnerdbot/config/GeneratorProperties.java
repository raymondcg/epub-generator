package org.webnerdbot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.webnerdbot.generator.ContentLayout;

@ConfigurationProperties(prefix = "epub.generator")
public class GeneratorProperties {

    /**
     * {@code per-chapter} (default) writes one XHTML per chapter. {@code single} writes one {@code content.xhtml}.
     */
    private String contentLayout = ContentLayout.PER_CHAPTER.token();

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
