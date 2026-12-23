<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=utf-8" />
        <title>${(bookTitle!"")?html}</title>
		<link rel="stylesheet" href="css/style.css" type="text/css" />
    </head>
    <body>
        <#list renderedChapters as item>
        <section class="body-rw Chapter-rw" epub:type="bodymatter chapter">
            <header>
                <h1 id="chapter_${(item.chapter.volumeSequence!1)?c}_${((item.chapter.chapterSequence)!1)?c}" class="chapter">${(item.chapter.title!"")?html}</h1>
            </header>
            <div class="chapter-body">
${item.renderedBody}
            </div>
        </section>
        </#list>
    </body>
</html>
