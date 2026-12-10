export const X_LINK = /^https?:\/\/(www\.|mobile\.)?(x|twitter|fxtwitter|vxtwitter|fixupx)\.com\/.+\/status/i;

export const looksLikeXLink = (text: string): boolean => X_LINK.test(text.trim());

/** Sites the server can fetch videos from (kept in step with the server's LinkDownloader). */
export const LINK_SITES = [
  "tiktok.com", "instagram.com", "facebook.com", "fb.watch", "fb.com",
  "x.com", "twitter.com", "snapchat.com", "threads.net", "threads.com",
  "youtube.com", "youtu.be", "reddit.com", "redd.it", "pinterest.com", "pin.it",
  "vimeo.com", "dailymotion.com", "streamable.com", "imgur.com", "tumblr.com",
  "twitch.tv", "likee.video", "kwai.com", "bilibili.com", "9gag.com", "giphy.com", "tenor.com",
];

/** A link from X or one of the other sites we can fetch from. */
export function looksLikeSupportedLink(text: string): boolean {
  const value = text.trim();
  if (looksLikeXLink(value)) return true;
  try {
    const url = new URL(value);
    if (url.protocol !== "https:" && url.protocol !== "http:") return false;
    const host = url.hostname.toLowerCase();
    return LINK_SITES.some((site) => host === site || host.endsWith(`.${site}`));
  } catch {
    return false;
  }
}

/** Short name of the site, for messages ("Getting the TikTok video…"). */
export function siteName(text: string): string {
  try {
    const host = new URL(text.trim()).hostname.toLowerCase();
    const names: Record<string, string> = {
      "tiktok.com": "TikTok", "instagram.com": "Instagram", "facebook.com": "Facebook", "fb.watch": "Facebook",
      "snapchat.com": "Snapchat", "threads.net": "Threads", "threads.com": "Threads", "youtube.com": "YouTube",
      "youtu.be": "YouTube", "reddit.com": "Reddit", "pinterest.com": "Pinterest", "x.com": "X", "twitter.com": "X",
    };
    const match = Object.keys(names).find((site) => host === site || host.endsWith(`.${site}`));
    return match ? names[match] : "the";
  } catch {
    return "the";
  }
}

/** Minimal typing for the WebCodecs ImageDecoder, which TypeScript's DOM types don't include yet. */
interface DecodedFrame {
  image: { duration: number | null; close(): void };
}
interface ImageDecoderLike {
  tracks: { ready: Promise<void>; selectedTrack: { frameCount: number } | null };
  decode(options: { frameIndex: number }): Promise<DecodedFrame>;
  close(): void;
}
type ImageDecoderCtor = new (init: { data: ArrayBuffer; type: string }) => ImageDecoderLike;

/**
 * Total length of an animated GIF or WebP in seconds, where the browser can tell us
 * (Chrome, Edge and Android). Returns null when unknown or not animated.
 */
export async function animatedImageDuration(file: File): Promise<number | null> {
  const Decoder = (window as unknown as { ImageDecoder?: ImageDecoderCtor }).ImageDecoder;
  if (!Decoder) return null;
  try {
    const decoder = new Decoder({ data: await file.arrayBuffer(), type: file.type });
    await decoder.tracks.ready;
    const frames = Math.min(decoder.tracks.selectedTrack?.frameCount ?? 0, 3000);
    if (frames <= 1) {
      decoder.close();
      return null;
    }
    let micros = 0;
    for (let i = 0; i < frames; i++) {
      const { image } = await decoder.decode({ frameIndex: i });
      micros += image.duration || 100_000;
      image.close();
    }
    decoder.close();
    return micros / 1e6;
  } catch {
    return null;
  }
}
