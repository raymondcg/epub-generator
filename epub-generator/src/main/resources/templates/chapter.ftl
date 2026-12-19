<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
    <head>
        <meta http-equiv="Content-Type" content="text/html; charset=utf-8" />
        <title>${(chapter.title!"")?html}</title>
		<link rel="stylesheet" href="css/style.css" type="text/css" />
    </head>
    <body>
        <section class="body-rw Chapter-rw" epub:type="bodymatter chapter">
            <header>
                <h1 id="chapter_${(chapter.volumeSequence!1)?c}_${((chapter.chapterSequence)!1)?c}" class="chapter">${(chapter.title!"")?html}</h1>
            </header>
            <div class="chapter-body">
${renderedBody}
            </div>
        </section>
    </body>
</html>
