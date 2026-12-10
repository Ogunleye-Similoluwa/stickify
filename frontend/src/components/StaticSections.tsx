import { REPO_URL } from "../lib/config";

export function Hero() {
  return (
    <section className="hero">
      <h1>
        Turn any GIF into a<br />
        <span className="accent">WhatsApp sticker</span>.
      </h1>
      <p className="lede">
        Paste a link from TikTok, Instagram, X, Facebook or Snapchat, or upload a GIF, video or image, trim the part you want, and get a 512×512 sticker
        that fits WhatsApp's size limits.
      </p>
    </section>
  );
}

export function HowTo() {
  return (
    <section className="howto" aria-labelledby="howto-title">
      <h2 id="howto-title">Getting it into WhatsApp</h2>
      <ol className="steps">
        <li>
          <h3>On a computer</h3>
          <p>
            Open WhatsApp Web or the desktop app, open any chat (a chat with yourself works), and drag the downloaded{" "}
            <code>.webp</code> file in. It sends as a sticker.
          </p>
        </li>
        <li>
          <h3>Save it on your phone</h3>
          <p>
            Open that chat on your phone, tap the sticker, and choose <strong>Add to Favorites</strong>. It's now in your
            sticker tray.
          </p>
        </li>
        <li>
          <h3>Stickers with sound</h3>
          <p>
            Tap <strong>Save clip with sound</strong>, then in WhatsApp open the sticker tray, tap <strong>Create</strong>, pick the
            clip and choose <strong>Add sound → Original sound</strong>. Needs the latest WhatsApp.
          </p>
        </li>
        <li>
          <h3>Install it</h3>
          <p>
            Tap <strong>Install app</strong> (or <strong>Add to Home Screen</strong> on iPhone). On Android you can then share a
            post straight to Stickify from TikTok, Instagram or X.
          </p>
        </li>
      </ol>
    </section>
  );
}

export function Footer() {
  return (
    <footer className="foot">
      <p>Only convert media you have the right to use. Stickers are made on your device. Links from TikTok, Instagram and similar sites are fetched by our server, and files sent to it are deleted right after.</p>
      <p>
        <a href="./privacy.html">Privacy</a> · <a href={REPO_URL}>Source on GitHub</a>
      </p>
      <p>Stickify is a product of ELREYTECH SOLUTIONS LTD (RC 10062612), Lagos, Nigeria.</p>
    </footer>
  );
}
