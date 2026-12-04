package com.guanyan.infrastructure.file;

import com.guanyan.common.exception.BusinessException;
import com.guanyan.common.exception.ErrorCode;
import com.guanyan.common.log.ErrorLogSanitizer;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.exception.TikaException;
import org.apache.tika.extractor.EmbeddedDocumentExtractor;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.parser.Parser;
import org.apache.tika.parser.pdf.PDFParserConfig;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.SAXException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service
public class DocumentParseService {
    private static final int MAX_TEXT_LENGTH = 5*1024*1024;

    private final TextCleaningService textCleaningService;
    private final ThreadPoolExecutor parseExecutor;
    private final DocumentParseProperties properties;

    @Autowired
    public DocumentParseService(TextCleaningService textCleaningService,
                                @Qualifier("documentParseExecutor")
                                ThreadPoolExecutor parseExecutor,
                                DocumentParseProperties properties) {
        this.textCleaningService = textCleaningService;
        this.parseExecutor = parseExecutor;
        this.properties = properties;
    }

    public DocumentParseService(TextCleaningService textCleaningService){
        this(textCleaningService,null,new DocumentParseProperties());
    }

    public String parseContent(MultipartFile file){
        String fileName = file.getOriginalFilename();
        log.info("开始解析文件: {}",fileName);
        if (file.isEmpty() || file.getSize() == 0){
            log.warn("文件为空: {}",fileName);
            return "";
        }

        try {
            String content = parseWithTimeout(file.getBytes());
            String cleanedContent = textCleaningService.cleanText(content);
            log.info("文件解析成功,提取文本长度: {}",cleanedContent.length());
            return cleanedContent;
        } catch (IOException e) {
            log.error("文件读取失败 :{}",ErrorLogSanitizer.summarize(e),
                    ErrorLogSanitizer.forLogging(e));
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"文件读取失败");
        }catch (BusinessException e){
            throw e;
        }
    }

    public String parseContent(byte[] fileBytes,String fileName){
        log.info("开始解析文件(从字节数组):{}",fileName);

        if (fileBytes == null || fileBytes.length == 0){
            log.warn("文件字节数组为空:{}",fileName);
            return "";
        }

        try {
            String content = parseWithTimeout(fileBytes);
            String cleanedContent = textCleaningService.cleanText(content);
            log.info("文件解析成功,提取文本长度:{}字符",cleanedContent.length());
            return cleanedContent;
        }catch (BusinessException e){
            throw e;
        }
    }

    private String parseContent(InputStream inputStream) throws IOException, TikaException, SAXException {
        AutoDetectParser parser = new AutoDetectParser();
        BodyContentHandler handler = new BodyContentHandler(MAX_TEXT_LENGTH);
        Metadata metadata = new Metadata();
        ParseContext context = new ParseContext();
        context.set(Parser.class, parser);
        context.set(EmbeddedDocumentExtractor.class,new NoOpEmbeddedDocumentExtractor());
        PDFParserConfig pdfConfig = new PDFParserConfig();
        pdfConfig.setExtractInlineImages(false);
        pdfConfig.setSortByPosition(true);
        context.set(PDFParserConfig.class, pdfConfig);
        parser.parse(inputStream,handler,metadata,context);
        return handler.toString();
    }

    private String parseWithTimeout(byte[] fileBytes){
        if (parseExecutor == null){
            return parseDirect(fileBytes);
        }
        var future = parseExecutor.submit(()->{
            try (InputStream inputStream = new ByteArrayInputStream(fileBytes)){
                return parseContent(inputStream);
            }
        });
        try {
            return future.get(properties.getTimeout().toMillis(), TimeUnit.MILLISECONDS);
        }catch (TimeoutException e){
            future.cancel(true);
            log.error("文档解析超时: timeoutMs={}",properties.getTimeout().toMillis(),
                    ErrorLogSanitizer.forLogging(e));
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"文档解析超时，请检查文件内容");
        }catch (InterruptedException e){
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"文档解析被中断");
        }catch (ExecutionException e){
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            log.error("文档解析失败:{}",ErrorLogSanitizer.summarize(cause),
                    ErrorLogSanitizer.forLogging(cause));
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"文档解析失败");
        }
    }

    private String parseDirect(byte[] fileBytes){
        try (InputStream inputStream = new ByteArrayInputStream(fileBytes)) {
            return parseContent(inputStream);

        }catch (IOException | TikaException | SAXException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"文件解析失败");
        }
    }

    public String downloadAndParseContent(FileStorageService storageService,String storageKey,String originalFilename){
        try {
            byte[] fileBytes = storageService.downloadFile(storageKey);
            if (fileBytes == null || fileBytes.length == 0){
                throw new BusinessException(ErrorCode.INTERNAL_ERROR,"下载文件失败");
            }
            return parseContent(fileBytes,originalFilename);
        }catch (BusinessException e){
            throw e;
        }catch (Exception e){
            log.error("下载并解析文件失败: storageKey={},error={}",storageKey,
                    ErrorLogSanitizer.summarize(e),ErrorLogSanitizer.forLogging(e));
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"下载文件并解析文件失败");
        }
    }

}
