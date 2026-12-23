<?xml version="1.0" encoding="utf-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"
	xmlns:epub="http://www.idpf.org/2007/ops">
<head>
<meta http-equiv="Content-Type" content="text/html; charset=utf-8" />
<title>Table of Contents</title>
<link rel="stylesheet" href="css/style.css" type="text/css" />
</head>
<body>
	<section class="frontmatter TableOfContents"
		epub:type="frontmatter toc">
		<header>
			<h1>Contents</h1>
		</header>
		<nav xmlns:epub="http://www.idpf.org/2007/ops" epub:type="toc"
			id="toc">
			<ol>
				<li><a href="cover.xhtml">Cover</a></li>
				<li class="toc-Preface-rw" id="toc-preface_001"><a
					href="preface_001.xhtml">Key Contributors</a></li>
				<#list chapters as chapter>
				<#assign chapterId = "chapter_${(chapter.volumeSequence!1)?c}_${((chapter.chapterSequence)!(chapter?index + 1))?c}">
				<#if perChapter>
				<li><a href="${chapterId}.xhtml">${(chapter.title!"")?html}</a></li>
				<#else>
				<li><a href="content.xhtml#${chapterId}">${(chapter.title!"")?html}</a></li>
				</#if>
				</#list>
				<li><a href="copyright.xhtml">Copyright Page</a></li>
			</ol>
		</nav>

		<nav xmlns:epub="http://www.idpf.org/2007/ops" epub:type="landmarks"
			id="guide">
			<h2>Guide</h2>
			<ol>
				<li><a epub:type="cover" href="cover.xhtml">Cover</a></li>
				<li><a epub:type="toc" href="#toc">Table of Contents</a></li>
				<#if chapters?has_content>
				<#assign firstId = "chapter_${(chapters[0].volumeSequence!1)?c}_${((chapters[0].chapterSequence)!1)?c}">
				<#if perChapter>
				<li><a epub:type="bodymatter" href="${firstId}.xhtml">Begin
						Reading</a></li>
				<#else>
				<li><a epub:type="bodymatter" href="content.xhtml">Begin
						Reading</a></li>
				</#if>
				</#if>
				<li><a epub:type="copyright-page" href="copyright.xhtml">Copyright
						Page</a></li>
			</ol>
		</nav>
	</section>
</body>
</html>
