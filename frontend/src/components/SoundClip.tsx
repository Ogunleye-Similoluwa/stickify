import { useState } from "react";
import { CancelledError, StickerError, soundClipInBrowser } from "../lib/browserConvert";
import type { PlanOptions } from "../lib/plan";

interface Props {
  /** The video to cut the clip from (the upload, or what the link fetched). */
  getSource(): Promise<{ blob: Blob; still: boolean } | null>;
  options: PlanOptions;
}

const isPhone = () => /android|iphone|ipad|ipod/i.test(navigator.userAgent);

/**
 * WhatsApp's sound stickers can only be made in WhatsApp's own sticker maker, so this saves a
 * square clip of the chosen part, with its sound, ready to turn into one there.
 */
export function SoundClip({ getSource, options }: Props) {
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function make() {
    setBusy(true);
    setError(null);
    try {
      const source = await getSource();
      if (!source) throw new StickerError("Couldn't read this video. Try uploading the file instead.");
      const clip = await soundClipInBrowser(source.blob, options);
      const file = new File([clip], "stickify-sound-clip.mp4", { type: "video/mp4" });
      if (isPhone() && typeof navigator.canShare === "function" && navigator.canShare({ files: [file] })) {
        try {
          await navigator.share({ files: [file] }); // choose "Save video" so it lands in your gallery
        } catch (err) {
          if ((err as Error)?.name === "AbortError") return;
          save(file);
        }
      } else {
        save(file);
      }
      setDone(true);
    } catch (err) {
      if (err instanceof CancelledError) return;
      setError(err instanceof StickerError ? err.message : "Couldn't make the clip on this device. Try again.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="sound-clip">
      <button className="ghost" type="button" id="sound-clip" onClick={make} disabled={busy}>
        {busy ? "Making clip with sound…" : "🔊 Save clip with sound"}
      </button>
      {error && <p className="error" role="alert">{error}</p>}
      <p className="hint">
        {done
          ? "Saved. In WhatsApp, open the sticker tray, tap Create, pick this clip, then Add sound → Original sound."
          : "For WhatsApp's new sound stickers: saves this part with its audio, ready for WhatsApp's sticker maker."}
      </p>
    </div>
  );
}

function save(file: File) {
  const url = URL.createObjectURL(file);
  const a = document.createElement("a");
  a.href = url;
  a.download = file.name;
  document.body.appendChild(a);
  a.click();
  a.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
