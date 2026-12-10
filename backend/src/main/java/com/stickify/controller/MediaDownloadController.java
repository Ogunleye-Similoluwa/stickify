package com.stickify.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.stickify.model.LinkLookupRequest;
import com.stickify.service.LinkDownloader;

import jakarta.validation.Valid;

/**
 * Fetches the video or picture behind a TikTok, Instagram, Facebook or similar link, so the
 * website can preview, trim and convert it like an uploaded file (sound included).
 */
@RestController
@RequestMapping("/api/media")
public class MediaDownloadController {

    private final LinkDownloader downloader;

    public MediaDownloadController(LinkDownloader downloader) {
        this.downloader = downloader;
    }

    @PostMapping(value = "/download", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> download(@Valid @RequestBody LinkLookupRequest request) {
        LinkDownloader.Download media = downloader.download(request.url());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.contentType()))
                .header("X-Media-Kind", media.kind())
                .header("Cache-Control", "no-store")
                .body(media.data());
    }
}
