package com.stickify.service;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.stickify.config.StickerProperties;
import com.stickify.exception.BusyException;
import com.stickify.exception.InvalidInputException;
import com.stickify.exception.MediaNotFoundException;
import com.stickify.exception.UpstreamException;

/**
 * Downloads the video or picture behind a TikTok, Instagram, Facebook, Snapchat (and similar)
 * link with yt-dlp, so the browser can preview, trim and convert it like an uploaded file.
 * Only known sites are accepted, and yt-dlp's generic extractor is switched off, so the server
 * never fetches arbitrary addresses.
 */
@Service
public class LinkDownloader {

    private static final Logger log = LoggerFactory.getLogger(LinkDownloader.class);

    /** Sites we accept, matched against the end of the link's host name. */
    static final Set<String> SITES = Set.of(
            "tiktok.com", "instagram.com", "facebook.com", "fb.watch", "fb.com",
            "x.com", "twitter.com", "snapchat.com", "threads.net", "threads.com",
            "youtube.com", "youtu.be", "reddit.com", "redd.it", "pinterest.com", "pin.it",
            "vimeo.com", "dailymotion.com", "streamable.com", "imgur.com", "tumblr.com",
            "twitch.tv", "likee.video", "kwai.com", "bilibili.com", "9gag.com", "giphy.com", "tenor.com");

    public record Download(byte[] data, String contentType, String kind) {}

    private final StickerProperties properties;
    private final Semaphore slots = new Semaphore(2, true);

    public LinkDownloader(StickerProperties properties) {
        this.properties = properties;
    }

    /** True when the link points at one of the sites we download from. */
    public static boolean supported(String link) {
        String host = hostOf(link);
        return host != null && SITES.stream().anyMatch(site -> host.equals(site) || host.endsWith("." + site));
    }

    static String hostOf(String link) {
        if (link == null) {
            return null;
        }
        try {
            URI uri = new URI(link.trim());
            String scheme = uri.getScheme();
            if (uri.getHost() == null || scheme == null
                    || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
                return null;
            }
            return uri.getHost().toLowerCase(Locale.ROOT);
        } catch (URISyntaxException e) {
            return null;
        }
    }

    public Download download(String link) {
        if (!supported(link)) {
            throw new InvalidInputException(
                    "That site isn't supported yet. Try TikTok, Instagram, Facebook, X or Snapchat, or upload the file.");
        }
        acquire();
        Path dir = null;
        try {
            dir = Files.createTempDirectory("stickify-link-");
            Path file = run(link.trim(), dir);
            byte[] data = Files.readAllBytes(file);
            String type = contentType(file.getFileName().toString());
            return new Download(data, type, type.startsWith("image/") ? "photo" : "video");
        } catch (IOException e) {
            throw new UpstreamException("Couldn't download that link. Please try again.", e);
        } finally {
            slots.release();
            deleteQuietly(dir);
        }
    }

    private Path run(String link, Path dir) throws IOException {
        List<String> command = command(link, dir);
        Process process = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).start();
        String output;
        try {
            boolean done = process.waitFor(properties.downloadTimeout().toSeconds(), TimeUnit.SECONDS);
            output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!done) {
                process.destroyForcibly();
                throw new UpstreamException("That link took too long to download. Try a shorter video, or upload the file.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new BusyException("Download was interrupted. Try again.");
        }
        if (process.exitValue() != 0) {
            log.info("yt-dlp failed for {}: {}", hostOf(link), lastLines(output));
            throw explain(output);
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName().toString().endsWith(".part"))
                    .max(Comparator.comparingLong(p -> p.toFile().length()))
                    .orElseThrow(() -> new MediaNotFoundException("That post has no video or picture we can use."));
        }
    }

    List<String> command(String link, Path dir) {
        List<String> command = new ArrayList<>(List.of(
                properties.ytDlpPath(),
                "--ies", "default,-generic",       // known sites only, never arbitrary pages
                "--no-playlist", "--no-progress", "--no-warnings", "--no-mtime",
                "--socket-timeout", "20",
                "--max-filesize", String.valueOf(properties.maxDownloadBytes()),
                // Small MP4 with sound: plenty for a 512px sticker, and every browser can decode it.
                "-f", "b[ext=mp4][height<=720]/bv*[ext=mp4][height<=720]+ba[ext=m4a]/b[height<=720]/bv*[height<=720]+ba/b",
                "-S", "vcodec:h264,res:720",
                "--merge-output-format", "mp4",
                "--ffmpeg-location", properties.ffmpegPath(),
                "-o", dir.resolve("media.%(ext)s").toString()));
        command.add("--");
        command.add(link);
        return command;
    }

    /** Turns yt-dlp's error output into something a visitor can act on. */
    static RuntimeException explain(String output) {
        String text = output.toLowerCase(Locale.ROOT);
        if (text.contains("max-filesize") || text.contains("larger than max")) {
            return new InvalidInputException("That video is too big to fetch. Save a shorter part on your phone and upload it instead.");
        }
        if (text.contains("login") || text.contains("log in") || text.contains("sign in") || text.contains("cookies")
                || text.contains("rate-limit") || text.contains("rate limit")) {
            return new UpstreamException("That site wants a login before sharing this video. Save the video on your phone and upload it instead.");
        }
        if (text.contains("private") || text.contains("unavailable") || text.contains("not available")
                || text.contains("removed") || text.contains("404")) {
            return new MediaNotFoundException("We couldn't get that post. It may be private, deleted or not public.");
        }
        if (text.contains("unsupported url") || text.contains("no suitable extractor") || text.contains("no video") || text.contains("no media")) {
            return new MediaNotFoundException("That link has no video or picture we can use.");
        }
        return new UpstreamException("Couldn't download that link. Save the video on your phone and upload it instead.");
    }

    static String contentType(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".webm")) return "video/webm";
        if (n.endsWith(".mov")) return "video/quicktime";
        if (n.endsWith(".gif")) return "image/gif";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".webp")) return "image/webp";
        return "video/mp4";
    }

    private void acquire() {
        try {
            if (!slots.tryAcquire(30, TimeUnit.SECONDS)) {
                throw new BusyException("Lots of people are fetching videos right now. Try again in a moment.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusyException("Request was interrupted. Try again.");
        }
    }

    private static String lastLines(String output) {
        String[] lines = output.strip().split("\\R");
        int from = Math.max(0, lines.length - 3);
        return String.join(" | ", java.util.Arrays.copyOfRange(lines, from, lines.length));
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException ignored) {
            // temp files are cleaned up by the OS eventually
        }
    }
}
