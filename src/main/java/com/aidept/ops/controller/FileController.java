package com.aidept.ops.controller;

import com.aidept.ops.common.ApiResponse;
import com.aidept.ops.common.AttachmentBizType;
import com.aidept.ops.dto.AttachmentResponse;
import com.aidept.ops.entity.SystemAttachment;
import com.aidept.ops.service.FileStorageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

@Tag(name = "附件与多媒体文件", description = "宣传视频、汇报 PPT、架构图的本地上传、流式预览与下载")
@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private static final long MAX_CHUNK_BYTES = 2 * 1024 * 1024L;

    private final FileStorageService fileStorageService;

    public FileController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @Operation(summary = "上传附件（宣传视频 / 汇报PPT / 架构图）")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AttachmentResponse>> upload(
            @Parameter(description = "待上传的本地文件") @RequestParam("file") MultipartFile file,
            @Parameter(description = "附件类型：PROMO_VIDEO(宣传视频) / PPT(汇报PPT) / ARCHITECTURE(架构图)") @RequestParam("bizType") AttachmentBizType bizType
    ) {
        AttachmentResponse response = fileStorageService.upload(file, bizType);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response));
    }

    @Operation(summary = "在线预览或流式播放附件（支持视频 HTTP Range 拖拽）")
    @GetMapping("/{id}/preview")
    public ResponseEntity<Resource> preview(
            @Parameter(description = "附件ID", example = "1") @PathVariable Long id,
            @Parameter(hidden = true) @RequestHeader HttpHeaders requestHeaders,
            HttpServletResponse httpResponse) throws IOException {
        SystemAttachment attachment = fileStorageService.getAttachment(id);
        Path filePath = fileStorageService.resolveFilePath(attachment);
        long contentLength = Files.size(filePath);
        MediaType mediaType = resolveMediaType(attachment.getContentType());

        List<HttpRange> ranges;
        try {
            ranges = requestHeaders.getRange();
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                    .header(HttpHeaders.CONTENT_RANGE, "bytes */" + contentLength)
                    .build();
        }

        if (!ranges.isEmpty()) {
            HttpRange range = ranges.get(0);
            long start = range.getRangeStart(contentLength);
            long requestedEnd = range.getRangeEnd(contentLength);
            if (start >= contentLength || start > requestedEnd) {
                return ResponseEntity.status(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE)
                        .header(HttpHeaders.CONTENT_RANGE, "bytes */" + contentLength)
                        .build();
            }
            long chunkLength = Math.min(MAX_CHUNK_BYTES, requestedEnd - start + 1);
            long actualEnd = start + chunkLength - 1;
            Resource partialResource = new BoundedFileResource(filePath, start, chunkLength);

            ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                    .contentType(mediaType)
                    .contentLength(chunkLength)
                    .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                    .header(HttpHeaders.CONTENT_RANGE, "bytes " + start + "-" + actualEnd + "/" + contentLength);
            applySafePreviewHeaders(httpResponse, mediaType);
            return builder.body(partialResource);
        }

        Resource resource = new FileSystemResource(filePath);
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(contentLength)
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename(attachment.getOriginalName(), StandardCharsets.UTF_8)
                                .build().toString());
        applySafePreviewHeaders(httpResponse, mediaType);
        return builder.body(resource);
    }

    @Operation(summary = "下载原始附件（保留中文原文件名）")
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(
            @Parameter(description = "附件ID", example = "1") @PathVariable Long id) throws IOException {
        SystemAttachment attachment = fileStorageService.getAttachment(id);
        Path filePath = fileStorageService.resolveFilePath(attachment);
        Resource resource = new FileSystemResource(filePath);
        MediaType mediaType = resolveMediaType(attachment.getContentType());

        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(resource.contentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(attachment.getOriginalName(), StandardCharsets.UTF_8)
                                .build().toString())
                .body(resource);
    }

    @Operation(summary = "删除指定未绑定的临时附件及本地存储文件")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(
            @Parameter(description = "附件ID", example = "1") @PathVariable Long id) {
        fileStorageService.deleteAttachment(id);
        return ApiResponse.ok();
    }

    private MediaType resolveMediaType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(contentType);
        } catch (Exception ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private void applySafePreviewHeaders(HttpServletResponse httpResponse, MediaType mediaType) {
        httpResponse.setHeader("X-Content-Type-Options", "nosniff");
        if ("image/svg+xml".equalsIgnoreCase(mediaType.toString())) {
            httpResponse.setHeader("Content-Security-Policy", "sandbox; frame-ancestors 'none'");
        }
    }

    private static final class BoundedFileResource extends AbstractResource {
        private final Path path;
        private final long offset;
        private final long length;

        BoundedFileResource(Path path, long offset, long length) {
            this.path = path;
            this.offset = offset;
            this.length = length;
        }

        @Override
        public String getDescription() {
            return "BoundedFileResource[" + path.getFileName() + " @" + offset + "+" + length + "]";
        }

        @Override
        public long contentLength() {
            return length;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            return new BoundedFileInputStream(path, offset, length);
        }
    }

    private static final class BoundedFileInputStream extends InputStream {
        private final SeekableByteChannel channel;
        private long remaining;

        BoundedFileInputStream(Path path, long offset, long length) throws IOException {
            SeekableByteChannel opened = Files.newByteChannel(path, StandardOpenOption.READ);
            try {
                opened.position(offset);
            } catch (IOException ex) {
                opened.close();
                throw ex;
            }
            this.channel = opened;
            this.remaining = length;
        }

        @Override
        public int read() throws IOException {
            byte[] one = new byte[1];
            int count = read(one, 0, 1);
            return count == -1 ? -1 : (one[0] & 0xFF);
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            int toRead = (int) Math.min(len, remaining);
            ByteBuffer buffer = ByteBuffer.wrap(b, off, toRead);
            int read = channel.read(buffer);
            if (read > 0) {
                remaining -= read;
            }
            return read;
        }

        @Override
        public void close() throws IOException {
            channel.close();
        }
    }
}
