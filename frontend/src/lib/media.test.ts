import { describe, expect, it } from "vitest";
import { looksLikeSupportedLink, siteName } from "./media";

describe("looksLikeSupportedLink", () => {
  it("accepts posts from the sites we fetch", () => {
    for (const link of [
      "https://x.com/someone/status/1790000000000000000",
      "https://www.tiktok.com/@someone/video/7400000000000000000",
      "https://vm.tiktok.com/ZMabc123/",
      "https://www.instagram.com/reel/C9abcdEFgh/",
      "https://fb.watch/abc/",
      "https://www.snapchat.com/spotlight/abc",
    ]) expect(looksLikeSupportedLink(link)).toBe(true);
  });

  it("rejects everything else", () => {
    for (const link of ["", "hello", "https://example.com/video.mp4", "https://tiktok.com.evil.example/x", "ftp://tiktok.com/x"])
      expect(looksLikeSupportedLink(link)).toBe(false);
  });

  it("names the site", () => {
    expect(siteName("https://vm.tiktok.com/abc")).toBe("TikTok");
    expect(siteName("https://www.instagram.com/reel/abc")).toBe("Instagram");
  });
});
