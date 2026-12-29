"""Run after python3 docs/site.py build with Playwright and Chromium installed."""

from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from shutil import which
from threading import Thread

from playwright.sync_api import sync_playwright


def test_copy_and_install():
    root = Path(__file__).resolve().parents[1] / "_site"
    assert (root / "pt-br/index.html").exists(), "Build the website first"
    handler = partial(SimpleHTTPRequestHandler, directory=str(root))
    with ThreadingHTTPServer(("127.0.0.1", 0), handler) as server, sync_playwright() as pw:
        Thread(target=server.serve_forever, daemon=True).start()
        try:
            browser = pw.chromium.launch(executable_path=which("chromium"))
            base = f"http://127.0.0.1:{server.server_port}/pt-br/"
            for width in (360, 1366):
                page = browser.new_page(
                    viewport={"width": width, "height": 800},
                    permissions=["clipboard-write", "clipboard-read"],
                )
                page.goto(base, wait_until="domcontentloaded")
                assert page.evaluate("document.documentElement.scrollWidth") <= width
                copy = page.locator("[data-copy]")
                copy.click()
                page.get_by_role("button", name="Copiado").wait_for()
                copy.click()
                # Wait for both reset timers in the original regression.
                page.wait_for_timeout(2200)
                assert copy.inner_text() == "Copiar"
                assert page.evaluate("navigator.clipboard.readText()") == "opentvproject.com/apk"
                page.locator('nav a[href$="install/"]').click()
                page.wait_for_url(base + "install/")
                page.close()
            browser.close()
        finally:
            server.shutdown()


if __name__ == "__main__":
    test_copy_and_install()
