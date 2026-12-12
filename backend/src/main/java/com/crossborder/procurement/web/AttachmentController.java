package com.crossborder.procurement.web;

import com.crossborder.procurement.domain.Attachment;
import com.crossborder.procurement.security.AuthUser;
import com.crossborder.procurement.security.CurrentUser;
import com.crossborder.procurement.service.AttachmentService;
import com.crossborder.procurement.web.dto.DemandDtos;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/attachments")
@RequiredArgsConstructor
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final CurrentUser currentUser;

    @PostMapping
    public DemandDtos.AttachmentView upload(@RequestParam("file") MultipartFile file) {
        AuthUser user = currentUser.require();
        Attachment attachment = attachmentService.upload(file, user);
        return new DemandDtos.AttachmentView(attachment.getId(), attachment.getFileName(),
                attachment.getContentType(), attachment.getSizeBytes(),
                attachmentService.publicUrl(attachment.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        AuthUser user = currentUser.require();
        Attachment attachment = attachmentService.requireAuthorized(id, user);
        Resource resource = attachmentService.open(id, user);
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(attachment.getFileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.getContentType()))
                .contentLength(attachment.getSizeBytes())
                .cacheControl(CacheControl.maxAge(0, TimeUnit.SECONDS).cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}
