package com.eims.api.controller;

import com.eims.api.service.FileStorageService;
import com.eims.api.service.FileStorageService.StoredFile;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.nio.file.Files;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/files")
@Tag(name = "File Storage", description = "Secure upload and download of employee photos, leave attachments, and documents")
public class FileController {

    private final FileStorageService storage;

    public FileController(FileStorageService storage) {
        this.storage = storage;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StoredFile upload(@RequestParam("file") MultipartFile file,
                             @RequestParam(defaultValue = "documents") String category) {
        return storage.store(category, file);
    }

    @GetMapping("/view/{category}/{filename}")
    public ResponseEntity<Resource> view(@PathVariable String category,
                                         @PathVariable String filename,
                                         @RequestParam(defaultValue = "false") boolean download) throws IOException {
        Resource resource = storage.loadAsResource(category, filename);
        String contentType = Files.probeContentType(resource.getFile().toPath());
        if (contentType == null || contentType.isBlank()) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        String disposition = (download ? "attachment" : "inline") + "; filename=\"" + resource.getFilename() + "\"";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(resource);
    }
}
