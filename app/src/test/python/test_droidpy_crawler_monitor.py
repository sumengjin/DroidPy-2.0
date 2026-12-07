import textwrap
import unittest
from pathlib import Path
from types import SimpleNamespace

import droidpy_crawler_monitor as monitor


def response(status=200, url="https://example.test/data", headers=None, body=b"", history=None):
    return SimpleNamespace(
        status_code=status,
        url=url,
        headers=headers or {},
        content=body,
        encoding="utf-8",
        history=history or [],
    )


class CrawlerResponseClassifierTests(unittest.TestCase):
    def test_embedded_pty_runner_template_is_valid_python(self):
        source_path = Path(
            "app/src/main/java/org/droidpy/next/EmbeddedTermuxBridge.kt"
        )
        kotlin_source = source_path.read_text(encoding="utf-8")
        write_start = kotlin_source.find("runner.writeText(")
        self.assertGreaterEqual(write_start, 0, "Could not locate PTY runner writer")
        template_start = kotlin_source.find('"""', write_start)
        self.assertGreaterEqual(template_start, 0, "Could not locate PTY runner template start")
        template_start += 3
        template_end = kotlin_source.find('""".trimIndent()', template_start)
        self.assertGreaterEqual(template_end, 0, "Could not locate PTY runner template end")
        runner_source = textwrap.dedent(kotlin_source[template_start:template_end])
        # Resolve Kotlin template expressions to harmless Python literals before parsing.
        for expression, replacement in (
            ("${rows.coerceIn(5, 200)}", "24"),
            ("${columns.coerceIn(20, 300)}", "80"),
            ("${port}", "8767"),
            ("${crawlerToken}", "test-token"),
        ):
            runner_source = runner_source.replace(expression, replacement)
        self.assertNotIn("${", runner_source, "Unresolved Kotlin template expression")
        try:
            compile(runner_source, "droidpy-pty-runner.py", "exec")
        except SyntaxError as error:
            self.fail(
                f"Embedded PTY runner has invalid Python at line {error.lineno}: "
                f"{error.msg}\\n{error.text or ''}"
            )

    def test_401_requires_login(self):
        self.assertIn("401", monitor._classify(response(status=401)))

    def test_cloudflare_challenge_header(self):
        result = monitor._classify(response(
            status=403,
            headers={"cf-mitigated": "challenge"},
        ))
        self.assertIn("人機驗證", result)

    def test_challenge_body(self):
        result = monitor._classify(response(
            status=403,
            body=b"<html>Verify you are human - challenge-platform</html>",
        ))
        self.assertIn("人機驗證", result)

    def test_login_form(self):
        result = monitor._classify(response(
            status=200,
            body=b'<form><input type="password" name="password"></form>',
        ))
        self.assertIn("登入", result)

    def test_login_redirect_path(self):
        history = [SimpleNamespace(url="https://example.test/login")]
        self.assertIn("登入頁", monitor._classify(response(history=history)))

    def test_generic_forbidden_is_not_assumed_to_be_login(self):
        self.assertIsNone(monitor._classify(response(
            status=403,
            body=b"Access denied by policy",
        )))

    def test_rate_limit_alone_does_not_open_browser(self):
        self.assertIsNone(monitor._classify(response(
            status=429,
            headers={"Retry-After": "30"},
            body=b"Too many requests",
        )))

    def test_streaming_response_body_is_not_consumed_for_classification(self):
        self.assertIsNone(monitor._classify(response(
            status=200,
            body=b"captcha",
        ), inspect_body=False))

    def test_cloudflare_just_a_moment_page(self):
        result = monitor._classify(response(
            status=200,
            body=b"<title>Just a moment...</title>",
        ))
        self.assertIn("人機驗證", result)

    def test_browser_session_is_reused_by_new_requests_sessions(self):
        class CookieJar:
            def __init__(self):
                self.values = []
            def set_cookie(self, cookie):
                self.values.append(cookie)

        class Session:
            def __init__(self):
                self.cookies = CookieJar()
                self.headers = {}

        class Prepared:
            url = "https://example.test/data"
            headers = {"Cookie": "stale=1"}
            def prepare_cookies(self, jar):
                self.prepared = jar

        host = "example.test"
        monitor._BROWSER_SESSIONS[host] = {
            "cookies": {"session_id": "fresh"},
            "user_agent": "DroidPy Browser UA",
        }
        try:
            session = Session()
            request = Prepared()
            monitor._apply_browser_state(
                session, request,
                lambda **kwargs: kwargs,
            )
            self.assertEqual(session.cookies.values[0]["name"], "session_id")
            self.assertEqual(session.cookies.values[0]["value"], "fresh")
            self.assertEqual(session.headers["User-Agent"], "DroidPy Browser UA")
            self.assertIs(request.prepared, session.cookies)
            self.assertEqual(request.headers["User-Agent"], "DroidPy Browser UA")
        finally:
            monitor._BROWSER_SESSIONS.pop(host, None)


if __name__ == "__main__":
    unittest.main()
