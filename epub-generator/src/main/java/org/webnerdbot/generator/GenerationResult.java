package org.webnerdbot.generator;

/**
 * In-memory EPUB bytes plus slim EpubCheck counts. Does not retain CustomReport/MasterReport.
 */
public record GenerationResult(byte[]epubBytes,String epubFileName,EpubCheckReportDto report){}