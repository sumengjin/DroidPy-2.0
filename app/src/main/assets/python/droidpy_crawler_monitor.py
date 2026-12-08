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
_SESSION_LOCK = threading.RLock()
_BROWSER_SESSIONS = {}
_INTERVENTION_LOCK = threading.Lock()
_PAUSE_EVENT = threading.Event()
_PAUSE_EVENT.set()
_LOGIN_PATH = re.compile(r"/(?:login|log-in|signin|sign-in|authenticate|auth)(?:/|$)", re.I)
_CHALLENGE_MARKERS = (
    "cf-chl-", "cf-mitigated", "cf-browser-verification", "captcha",
    "hcaptcha", "recaptcha", "verify you are human", "checking your browser",
    "just a moment", "challenge-platform", "enable javascript and cookies",
    "attention required", "bot detection", "automated traffic", "are you a robot",
    "security check", "datadome", "px-captcha", "perimeterx", "akamai bot manager",
)
_LOGIN_MARKERS = (
    'type="password"', "type='password'", "name=\"password\"",
    "name='password'", "sign in to continue", "log in to continue",
    "please sign in", "please log in", "authentication required",
    "session expired", "your session has expired",
)


def _host(url):
    try:
        return (urlsplit(url).hostname or "").lower()
    except Exception:
        return ""


def _classify(response, inspect_body=True):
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
    body = ""
    if inspect_body:
        try:
            body = bytes(getattr(response, "content", b"") or b"")[:65536].decode(
                getattr(response, "encoding", None) or "utf-8", errors="ignore"
            ).lower()
        except Exception:
            body = ""
    challenge = mitigated == "challenge" or any(marker in body for marker in _CHALLENGE_MARKERS)
    login_form = any(marker in body for marker in _LOGIN_MARKERS)
    # Some sites return a branded challenge or login page with HTTP 404.
    # Only explicit page markers qualify; a generic 404 must never open the browser.
    if challenge and status in (200, 403, 404, 429, 503):
        return "網站出現人機驗證或安全挑戰"
    if login_form and status in (200, 302, 303, 401, 403, 404):
        return "網站回傳登入表單或登入失效頁面"
    return None


def _request_browser_session(url, reason, status):
    if not _BRIDGE or not _TOKEN:
        return None
    host = _host(url)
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


def browser_session(url):
    """Return a copy of the latest browser state captured for this URL's host.

    The result may contain authentication material. Do not print it or include it
    in diagnostics. Storage values are exposed for site-specific crawler adapters.
    """
    host = _host(url)
    if not host:
        return {}
    with _SESSION_LOCK:
        state = _BROWSER_SESSIONS.get(host)
        if not state:
            return {}
        return {
            "cookies": dict(state.get("cookies") or {}),
            "user_agent": state.get("user_agent"),
            "origin": state.get("origin"),
            "local_storage": dict(state.get("local_storage") or {}),
            "session_storage": dict(state.get("session_storage") or {}),
        }


def browser_storage(url, area="local"):
    """Return localStorage or sessionStorage captured from the manual browser."""
    if area not in ("local", "session"):
        raise ValueError("area must be 'local' or 'session'")
    return browser_session(url).get(area + "_storage", {})


def _apply_browser_state(session, request, create_cookie):
    host = _host(getattr(request, "url", ""))
    if not host:
        return
    with _SESSION_LOCK:
        state = _BROWSER_SESSIONS.get(host)
    if not state:
        return
    for name, value in state.get("cookies", {}).items():
        try:
            session.cookies.set_cookie(
                create_cookie(name=str(name), value=str(value), domain=host, path="/")
            )
        except Exception:
            continue
    user_agent = state.get("user_agent")
    if user_agent:
        session.headers["User-Agent"] = str(user_agent)
    request.headers.pop("Cookie", None)
    try:
        request.prepare_cookies(session.cookies)
    except Exception:
        pass
    if user_agent:
        request.headers["User-Agent"] = str(user_agent)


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
        # Other request threads wait while one challenge is handed to the user.
        _PAUSE_EVENT.wait()
        if not getattr(_LOCAL, "inside", False):
            _apply_browser_state(session, request, create_cookie)
        response = original_send(session, request, **kwargs)
        if getattr(_LOCAL, "inside", False):
            return response
        method = str(getattr(request, "method", "GET") or "GET").upper()
        if method not in ("GET", "HEAD", "OPTIONS"):
            return response
        decision = _classify(response, inspect_body=not bool(kwargs.get("stream", False)))
        if not decision:
            return response

        handoff = None
        with _INTERVENTION_LOCK:
            _PAUSE_EVENT.clear()
            _LOCAL.inside = True
            try:
                handoff = _request_browser_session(
                    str(getattr(response, "url", "") or ""), decision,
                    getattr(response, "status_code", 0),
                )
                # Publish cookies before releasing other request threads from the gate.
                if handoff and handoff.get("approved"):
                    session_data = handoff.get("session") or {}
                    host = _host(str(session_data.get("url") or response.url))
                    cookies = session_data.get("cookies") or {}
                    headers = session_data.get("headers") or {}
                    user_agent = headers.get("User-Agent") if isinstance(headers, dict) else None
                    if host:
                        with _SESSION_LOCK:
                            local_storage = session_data.get("local_storage") or {}
                            session_storage = session_data.get("session_storage") or {}
                            _BROWSER_SESSIONS[host] = {
                                "cookies": dict(cookies) if isinstance(cookies, dict) else {},
                                "user_agent": str(user_agent) if user_agent else None,
                                "origin": str(session_data.get("origin") or ""),
                                "local_storage": dict(local_storage) if isinstance(local_storage, dict) else {},
                                "session_storage": dict(session_storage) if isinstance(session_storage, dict) else {},
                                "updated_at": time.monotonic(),
                            }
            finally:
                _LOCAL.inside = False
                _PAUSE_EVENT.set()

        if not handoff or not handoff.get("approved"):
            return response

        # Apply the new browser session to this request and future Requests sessions.
        retry = request.copy()
        retry.headers.pop("Cookie", None)
        _apply_browser_state(session, retry, create_cookie)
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
