import unittest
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


if __name__ == "__main__":
    unittest.main()
