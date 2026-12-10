package com.stickify.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.stickify.config.StickerProperties;
import com.stickify.exception.InvalidInputException;
import com.stickify.exception.MediaNotFoundException;
import com.stickify.exception.UpstreamException;

class LinkDownloaderTest {

    private final LinkDownloader downloader = new LinkDownloader(new StickerProperties(
            "ffmpeg", 500_000, 100_000, 10, 6, 25L * 1024 * 1024, 2, Duration.ofSeconds(60),
            List.of("*"), 30, Duration.ofMinutes(10), "https://api.fxtwitter.com", "yt-dlp", Duration.ofSeconds(120)));

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.tiktok.com/@someone/video/7400000000000000000",
            "https://vm.tiktok.com/ZMabc123/",
            "https://www.instagram.com/reel/C9abcdEFgh/",
            "https://www.facebook.com/watch?v=123",
            "https://fb.watch/abc/",
            "https://x.com/someone/status/1790000000000000000",
            "https://www.snapchat.com/spotlight/abc",
            "https://youtube.com/shorts/abc",
            "https://www.threads.net/@someone/post/abc"
    })
    void acceptsKnownSites(String link) {
        assertThat(LinkDownloader.supported(link)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "not a link", "ftp://tiktok.com/x",
            "http://localhost:8080/api/internal/handoff/ABCDE",
            "http://127.0.0.1/x", "http://169.254.169.254/latest/meta-data",
            "https://tiktok.com.evil.example/video",
            "https://eviltiktok.com/video",
            "https://example.com/video.mp4"
    })
    void refusesEverythingElse(String link) {
        assertThat(LinkDownloader.supported(link)).isFalse();
    }

    @Test
    void unsupportedLinksNeverReachYtDlp() {
        assertThatThrownBy(() -> downloader.download("http://localhost:8080/api/health"))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void neverUsesTheGenericExtractorAndKeepsTheLinkLast() {
        List<String> command = downloader.command("https://www.tiktok.com/@a/video/1", Path.of("/tmp/x"));
        assertThat(command).containsSequence("--ies", "default,-generic");
        assertThat(command).contains("--no-playlist", "--max-filesize");
        assertThat(command.get(command.size() - 2)).isEqualTo("--");
        assertThat(command.get(command.size() - 1)).isEqualTo("https://www.tiktok.com/@a/video/1");
    }

    @Test
    void explainsCommonFailures() {
        assertThat(LinkDownloader.explain("ERROR: [Instagram] abc: Requested content is not available, rate-limit reached or login required"))
                .isInstanceOf(UpstreamException.class).hasMessageContaining("login");
        assertThat(LinkDownloader.explain("ERROR: This video is private"))
                .isInstanceOf(MediaNotFoundException.class);
        assertThat(LinkDownloader.explain("File is larger than max-filesize (30000000 bytes > 26214400 bytes). Aborting."))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void namesTheContentType() {
        assertThat(LinkDownloader.contentType("media.mp4")).isEqualTo("video/mp4");
        assertThat(LinkDownloader.contentType("media.jpg")).isEqualTo("image/jpeg");
        assertThat(LinkDownloader.contentType("media.webm")).isEqualTo("video/webm");
    }
}
