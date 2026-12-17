<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=utf-8" />
        <title>Key Contributors</title>
		<link rel="stylesheet" href="css/style.css" type="text/css" />
    </head>
    <body>
        <section class="frontmatter-rw Preface-rw" epub:type="frontmatter colophon">
            <header>
                <h1>Key Contributors:</h1>
            </header>
			<h3>Author: ${(author!"")?html}</h3>
			<h3>Translator: ${(translator!"")?html}</h3>
			<h3>Editor: ${(editor!"")?html}</h3>

            <header>
                <h1>Reading progress</h1>
            </header>
            <#if lastReadHref??>
            <p>Last chapter read: <a href="${lastReadHref?html}">${(lastReadLabel!"")?html}</a></p>
            <#elseif lastReadLabel??>
            <p>Last chapter read: ${(lastReadLabel!"")?html}</p>
            <#else>
            <p>Last chapter read: not set</p>
            </#if>
            <ul>
                <li>Total chapters: ${totalChapters!0}</li>
                <li>Chapters with a body: ${chaptersWithBody!0}</li>
                <li>Chapters flagged to update: ${chaptersFlaggedUpdate!0}</li>
                <li>Source unavailable (no body): ${chaptersSourceUnavailableNoBody!0}</li>
            </ul>
        </section>
    </body>
</html>
