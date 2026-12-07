"""DroidPy's opt-in crawler response monitor.

Loaded only inside the user's Python script process. It observes Requests responses,
classifies likely login/challenge pages, and asks the native app for a browser handoff.
It never logs request headers, cookies, bodies, or query strings.
"""
import json
import os
import re
import threading
import time
import urllib.request
from urllib.parse import urlsplit

_ENABLED = os.environ.get("DROIDPY_CRAWLER_MONITOR") == "1"
_BRIDGE = os.environ.get("DROIDPY_BRIDGE_URL", "").rstrip("/")
_TOKEN = os.environ.get("DROIDPY_BRIDGE_TOKEN", "")
_INSTALLED = False
_LOCAL = threading.local()
_LAST_PROMPT = {}
_PROMPT_LOCK = threading.Lock()
_LOGIN_PATH = re.compile(r"/(?:login|log-in|signin|sign-in|authenticate|auth)(?:/|$)", re.I)
_CHALLENGE_MARKERS = (
    "cf-chl-", "cf-mitigated", "captcha", "hcaptcha", "recaptcha",
    "verify you are human", "checking your browser", "challenge-platform",
    "attention required", "bot detection", "security check", "datadome",
    "perimeterx", "akamai bot manager",
)
_LOGIN_MARKERS = (
    'type="password"', "type='password'", "name=\"password\"",
    "name='password'", "sign in", "log in", "login to continue",
    "session expired", "your session has expired",
)


def _host(url):
    try:
        return (urlsplit(url).hostname or "").lower()
    except Exception:
        return ""


def _classify(response):
    status = int(getattr(response, "status_code", 0) or 0)
    url = str(getattr(response, "url", "") or "")
    host = _host(url)
    if not host:
        return None
    history = getattr(response, "history", ()) or ()
    redirect_urls = [str(getattr(item, "url", "") or "") for item in history]
    if status == 401:
        return "網站要求重新登入（HTTP 401）"
    if any(_LOGIN_PATH.search(urlsplit(item).path or "") for item in redirect_urls + [url]):
        return "請求被重新導向登入頁"
    headers = getattr(response, "headers", {}) or {}
    mitigated = str(headers.get("cf-mitigated", "")).lower()
    try:
        body = bytes(getattr(response, "content", b"") or b"")[:65536].decode(
            getattr(response, "encoding", None) or "utf-8", errors="ignore"
        ).lower()
    except Exception:
        body = ""
    challenge = mitigated == "challenge" or any(marker in body for marker in _CHALLENGE_MARKERS)
    login_form = any(marker in body for marker in _LOGIN_MARKERS)
    if challenge and status in (200, 403, 429, 503):
        return "網站出現人機驗證或安全挑戰"
    if login_form and status in (200, 302, 303, 401, 403):
        return "網站回傳登入表單或登入失效頁面"
    return None


def _request_browser_session(url, reason, status):
    if not _BRIDGE or not _TOKEN:
        return None
    host = _host(url)
    now = time.monotonic()
    with _PROMPT_LOCK:
        if now - _LAST_PROMPT.get(host, 0.0) < 45.0:
            return None
        _LAST_PROMPT[host] = now
    payload = json.dumps({
        "url": url, "host": host, "reason": reason, "status": int(status or 0)
    }).encode("utf-8")
    request = urllib.request.Request(
        _BRIDGE + "/crawler/intervention", data=payload,
        headers={"Content-Type": "application/json; charset=utf-8", "X-DroidPy-Token": _TOKEN},
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=610) as response:
            result = json.loads(response.read().decode("utf-8"))
            return result if isinstance(result, dict) else None
    except Exception:
        return None


def _install_requests():
    try:
        import requests
        from requests.cookies import create_cookie
    except Exception:
        return False
    session_type = requests.sessions.Session
    original_send = session_type.send
    if getattr(original_send, "_droidpy_crawler_wrapped", False):
        return True

    def monitored_send(session, request, **kwargs):
        response = original_send(session, request, **kwargs)
        if getattr(_LOCAL, "inside", False):
            return response
        method = str(getattr(request, "method", "GET") or "GET").upper()
        if method not in ("GET", "HEAD", "OPTIONS"):
            return response
        decision = _classify(response)
        if not decision:
            return response
        _LOCAL.inside = True
        try:
            handoff = _request_browser_session(
                str(getattr(response, "url", "") or ""), decision,
                getattr(response, "status_code", 0),
            )
        finally:
            _LOCAL.inside = False
        if not handoff or not handoff.get("approved"):
            return response
        session_data = handoff.get("session") or {}
        cookies = session_data.get("cookies") or {}
        host = _host(str(session_data.get("url") or response.url))
        if host and isinstance(cookies, dict):
            for name, value in cookies.items():
                try:
                    session.cookies.set_cookie(
                        create_cookie(name=str(name), value=str(value), domain=host, path="/")
                    )
                except Exception:
                    continue
        headers = session_data.get("headers") or {}
        user_agent = headers.get("User-Agent") if isinstance(headers, dict) else None
        if user_agent:
            session.headers["User-Agent"] = str(user_agent)
        # Replay only idempotent retrieval methods; never repeat POST/PUT/PATCH/DELETE.
        retry = request.copy()
        retry.headers.pop("Cookie", None)
        try:
            retry.prepare_cookies(session.cookies)
        except Exception:
            pass
        if user_agent:
            retry.headers["User-Agent"] = str(user_agent)
        try:
            response.close()
        except Exception:
            pass
        return original_send(session, retry, **kwargs)

    monitored_send._droidpy_crawler_wrapped = True
    session_type.send = monitored_send
    return True


def install():
    global _INSTALLED
    if _INSTALLED or not _ENABLED:
        return
    _INSTALLED = True
    _install_requests()
