<?xml version="1.0" encoding="utf-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" xml:lang="en" unique-identifier="pub-id" prefix="cc: http://creativecommons.org/ns#">
    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
        <dc:title id="title">${(title!bookId)?html}</dc:title>
        <meta refines="#title" property="title-type">main</meta>
        <#if (author!"")?has_content>
        <dc:creator id="creator">${author?html}</dc:creator>
        <meta refines="#creator" property="file-as">${author?html}</meta>
        <meta refines="#creator" property="role" scheme="marc:relators">aut</meta>
        </#if>
        <dc:identifier id="pub-id">gitlab.com.webnerdbot.${bookId?html}</dc:identifier>
        <dc:language>en-US</dc:language>
        <meta property="dcterms:modified">${modifieddate?html}</meta>
        <dc:publisher>MySelf</dc:publisher>
        <#if (subject!"")?has_content>
		<dc:subject>${subject?html}</dc:subject>
        </#if>
		<dc:date>${crawldate?html}</dc:date>
        <#if (description!"")?has_content>
		<dc:description>${description?html}</dc:description>
        </#if>
    </metadata>

    <manifest>
        <item id="toc" properties="nav" href="toc.xhtml" media-type="application/xhtml+xml"/>
        <item id="copyright" href="copyright.xhtml" media-type="application/xhtml+xml"/>
        <item id="cover" href="cover.xhtml" media-type="application/xhtml+xml"/>
        <item id="cover-image" properties="cover-image" href="images/${coverFileName?html}" media-type="${coverMediaType?html}"/>
        <item id="style" href="css/style.css" media-type="text/css"/>
        <item id="xpreface_001" href="preface_001.xhtml" media-type="application/xhtml+xml"/>
        <#if perChapter>
        <#list chapters as chapter>
        <item id="chapter_${(chapter.volumeSequence!1)?c}_${((chapter.chapterSequence)!(chapter?index + 1))?c}" href="chapter_${(chapter.volumeSequence!1)?c}_${((chapter.chapterSequence)!(chapter?index + 1))?c}.xhtml" media-type="application/xhtml+xml"/>
        </#list>
        <#else>
        <item id="content" href="content.xhtml" media-type="application/xhtml+xml"/>
        </#if>
    </manifest>
    
    <spine>
        <itemref idref="cover" linear="no"/>
        <itemref idref="toc" linear="yes"/>
        <itemref idref="xpreface_001" linear="yes"/>
        <#if perChapter>
        <#list chapters as chapter>
        <itemref idref="chapter_${(chapter.volumeSequence!1)?c}_${((chapter.chapterSequence)!(chapter?index + 1))?c}" linear="yes"/>
        </#list>
        <#else>
        <itemref idref="content" linear="yes"/>
        </#if>
        <itemref idref="copyright" linear="yes"/>
    </spine>
    
</package>
