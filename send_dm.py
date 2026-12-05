"""Kirim 1 DM TikTok (streak) ke username target.

Dijalankan oleh GitHub Actions. Semua pengaturan (target, pesan, cookie) diambil
dari panel (Cloudflare Worker) memakai token sekali-pakai, hasilnya dilaporkan balik.

Env: PANEL_URL, JOB_TOKEN, RUN_URL (opsional)
"""
import json
import os
import random
import re
import sys
import time
import urllib.error
import urllib.request

from playwright.sync_api import TimeoutError as PWTimeout
from playwright.sync_api import sync_playwright

BASE = os.environ["PANEL_URL"].rstrip("/")
TOKEN = os.environ["JOB_TOKEN"]
RUN_URL = os.getenv("RUN_URL", "")
UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
)


class Fail(Exception):
    def __init__(self, code: str, detail: str):
        super().__init__(detail)
        self.code, self.detail = code, detail


def api(method: str, path: str, body=None, tries: int = 3):
    data = json.dumps(body).encode() if body is not None else None
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(
                BASE + path, data=data, method=method,
                headers={"User-Agent": "streak-tiktok-job/1.0", "Content-Type": "application/json"},
            )
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.loads(r.read().decode())
        except urllib.error.HTTPError as e:
            if e.code < 500:  # 4xx tidak perlu diulang
                raise
            last = e
        except Exception as e:
            last = e
        time.sleep(2 * (i + 1))
    raise last


def report(ok: bool, code: str, detail: str, cookies=None) -> None:
    body = {"t": TOKEN, "ok": ok, "code": code, "detail": detail, "runUrl": RUN_URL}
    if cookies:
        body["cookies"] = cookies
    try:
        api("POST", "/api/job/report", body)
    except Exception as e:
        print("Gagal lapor ke panel:", e)


def has_captcha(page) -> bool:
    sel = '#captcha_container, .captcha-verify-container, [class*="captcha_verify"], iframe[src*="captcha"]'
    return page.locator(sel).count() > 0


def has_login_wall(page) -> bool:
    sel = (
        '[data-e2e="top-login-button"], [data-e2e="nav-login-button"], '
        '[data-e2e="login-modal"], #loginContainer, [data-e2e="login-title"]'
    )
    return "/login" in page.url or page.locator(sel).count() > 0


def find_message_button(page):
    cands = [
        page.locator('[data-e2e="message-button"]'),
        page.locator('[data-e2e="user-message"]'),
        page.get_by_role("button", name=re.compile(r"^\s*(Message|Pesan)\s*$", re.I)),
    ]
    for _ in range(15):
        for loc in cands:
            if loc.count():
                return loc.first
        time.sleep(1)
    return None


def type_text(page, box, text: str) -> None:
    box.click()
    for ch in text:
        if ord(ch) < 128:
            page.keyboard.type(ch, delay=random.randint(50, 130))
        else:  # emoji / non-ASCII lebih andal lewat insert_text
            page.keyboard.insert_text(ch)
            page.wait_for_timeout(random.randint(50, 130))


def send(page, cfg) -> None:
    target, message = cfg["target"], cfg["message"]

    page.goto(f"https://www.tiktok.com/@{target}?lang=en", wait_until="domcontentloaded", timeout=45000)
    page.wait_for_timeout(5000)

    if has_captcha(page):
        raise Fail("captcha", "TikTok menampilkan captcha")
    body_text = page.inner_text("body")[:3000].lower()
    if "couldn't find this account" in body_text or "couldn’t find this account" in body_text:
        raise Fail("not_found", f"Akun @{target} tidak ditemukan")
    if has_login_wall(page):
        raise Fail("auth", "Cookie kedaluwarsa / belum login (diminta login)")

    btn = find_message_button(page)
    if btn is None:
        raise Fail("no_button", f"Tombol Message di profil @{target} tidak ada (belum saling follow / privasi / selector berubah)")
    btn.click()
    page.wait_for_timeout(4000)

    if has_captcha(page):
        raise Fail("captcha", "TikTok menampilkan captcha")
    if has_login_wall(page):
        raise Fail("auth", "Cookie kedaluwarsa (diminta login saat membuka chat)")

    box = page.locator('div[contenteditable="true"]').last
    try:
        box.wait_for(state="visible", timeout=15000)
    except PWTimeout:
        raise Fail("no_input", "Kolom pesan tidak muncul (selector berubah / chat tidak terbuka)")

    page.wait_for_timeout(1500)
    before = page.get_by_text(message, exact=True).count()
    type_text(page, box, message)
    page.wait_for_timeout(600)
    page.keyboard.press("Enter")

    for _ in range(10):
        page.wait_for_timeout(1000)
        if page.get_by_text(message, exact=True).count() > before:
            return
    raise Fail("unverified", "Pesan tidak terlihat muncul di chat setelah dikirim")


def tiktok_cookies(ctx) -> list:
    out = []
    for c in ctx.cookies():
        if "tiktok" in c.get("domain", ""):
            item = {k: c[k] for k in ("name", "value", "domain", "path", "secure", "httpOnly", "sameSite") if k in c}
            if c.get("expires", -1) and c["expires"] > 0:
                item["expires"] = c["expires"]
            out.append(item)
    return out


def main() -> None:
    try:
        cfg = api("GET", f"/api/job/config?t={TOKEN}")
    except Exception as e:
        report(False, "config", f"Gagal ambil konfigurasi dari panel: {e}")
        sys.exit(1)

    with sync_playwright() as p:
        browser = p.chromium.launch(headless=True, args=["--disable-blink-features=AutomationControlled"])
        ctx = browser.new_context(user_agent=UA, viewport={"width": 1366, "height": 850}, locale="en-US")
        ctx.add_cookies(cfg["cookies"])
        page = ctx.new_page()
        try:
            send(page, cfg)
        except Fail as f:
            try:
                page.screenshot(path="error.png", full_page=True)
            except Exception:
                pass
            report(False, f.code, f.detail)
            browser.close()
            sys.exit(1)
        except Exception as e:
            try:
                page.screenshot(path="error.png", full_page=True)
            except Exception:
                pass
            report(False, "error", f"{type(e).__name__}: {str(e)[:200]}")
            browser.close()
            sys.exit(1)

        cookies = tiktok_cookies(ctx)
        if not any(c["name"] == "sessionid" for c in cookies):
            cookies = None  # jangan timpa cookie lama dengan set yang rusak
        report(True, "ok", "terkirim", cookies)
        browser.close()
        print("OK: pesan terkirim")


if __name__ == "__main__":
    main()
