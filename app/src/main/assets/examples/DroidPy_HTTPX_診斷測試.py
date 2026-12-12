#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""DroidPy HTTPX 真實套件診斷；所有 HTTP 請求均由 MockTransport 處理，不連外網。"""
import asyncio
import inspect
import sys
import unittest
from unittest import mock

try:
    import httpx
except Exception as exc:
    print("【HTTPX 診斷】找不到 HTTPX。請先執行：python -m pip install httpx==0.28.1")
    print("原因：", exc)
    raise SystemExit(2)

try:
    import droidpy_crawler_monitor as monitor
except Exception as exc:
    print("【HTTPX 診斷】找不到 DroidPy 爬蟲監視模組，請確認由 DroidPy 內執行此腳本。")
    print("原因：", exc)
    raise SystemExit(2)

HOST = "droidpy-httpx-diagnostic.invalid"
BASE = "https://" + HOST

# DroidPy 的正式執行器會先設定 DROIDPY_CRAWLER_MONITOR=1 並呼叫 install()。
# CI 以相同環境變數模擬啟動；若執行器已安裝過，install() 會安全地直接返回。
if not getattr(monitor, "_INSTALLED", False):
    monitor.install()
monitor._PAUSE_EVENT.set()


def _browser_state(_host):
    return {"user_agent": "DroidPy HTTPX Diagnostic", "origin": BASE}


def _cookie_for(url, _state=None):
    path = str(url)
    if "/private/" in path:
        return "private_sid=private"
    if "/public/" in path:
        return "public_sid=public"
    return "sid=browser"


class HttpxApiCompatibilityTests(unittest.TestCase):
    def test_01_real_httpx_api_hooks_are_installed(self):
        """確認真實 HTTPX 同步與非同步私有傳輸鉤子可用。"""
        self.assertTrue(getattr(monitor, "_INSTALLED", False),
                        "DroidPy 爬蟲監視器沒有在 Python 啟動時安裝")
        self.assertTrue(callable(getattr(httpx.Client, "_send_single_request", None)))
        self.assertTrue(callable(getattr(httpx.AsyncClient, "_send_single_request", None)))
        self.assertTrue(getattr(httpx.Client.send, "_droidpy_crawler_wrapped", False))
        self.assertTrue(getattr(httpx.AsyncClient.send, "_droidpy_crawler_wrapped", False))
        self.assertTrue(getattr(httpx.Client._send_single_request, "_droidpy_cookie_scoped", False))
        self.assertTrue(getattr(httpx.AsyncClient._send_single_request, "_droidpy_cookie_scoped", False))
        sync_parameters = list(inspect.signature(httpx.Client._send_single_request).parameters)
        async_parameters = list(inspect.signature(httpx.AsyncClient._send_single_request).parameters)
        self.assertEqual(sync_parameters[-1], "request")
        self.assertEqual(async_parameters[-1], "request")

    def test_02_real_sync_client_injects_browser_cookie_and_user_agent(self):
        """使用真實 httpx.Client 驗證 Cookie 與 User-Agent 注入。"""
        seen = []

        def handler(request):
            seen.append({
                "cookie": request.headers.get("cookie"),
                "user_agent": request.headers.get("user-agent"),
            })
            return httpx.Response(200, text="ok")

        with mock.patch.object(monitor, "_browser_state", side_effect=_browser_state), \
             mock.patch.object(monitor, "_fetch_browser_cookie_header", side_effect=_cookie_for):
            with httpx.Client(transport=httpx.MockTransport(handler)) as client:
                response = client.get(BASE + "/data")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(seen[0]["cookie"], "sid=browser")
        self.assertEqual(seen[0]["user_agent"], "DroidPy HTTPX Diagnostic")

    def test_03_real_async_client_injects_browser_cookie_and_user_agent(self):
        """使用真實 httpx.AsyncClient 驗證 Cookie 與 User-Agent 注入。"""
        seen = []

        async def handler(request):
            seen.append({
                "cookie": request.headers.get("cookie"),
                "user_agent": request.headers.get("user-agent"),
            })
            return httpx.Response(200, text="ok")

        async def run():
            with mock.patch.object(monitor, "_browser_state", side_effect=_browser_state), \
                 mock.patch.object(monitor, "_fetch_browser_cookie_header", side_effect=_cookie_for):
                async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as client:
                    return await client.get(BASE + "/data")

        response = asyncio.run(run())
        self.assertEqual(response.status_code, 200)
        self.assertEqual(seen[0]["cookie"], "sid=browser")
        self.assertEqual(seen[0]["user_agent"], "DroidPy HTTPX Diagnostic")

    def test_04_real_redirect_rescopes_cookie_for_each_hop(self):
        """使用真實重新導向流程確認上一跳的瀏覽器 Cookie 不會外洩。"""
        seen = []

        def handler(request):
            seen.append((str(request.url), request.headers.get("cookie", "")))
            if request.url.path == "/private/start":
                return httpx.Response(302, headers={"Location": "/public/data"})
            return httpx.Response(200, text="ok")

        with mock.patch.object(monitor, "_browser_state", side_effect=_browser_state), \
             mock.patch.object(monitor, "_fetch_browser_cookie_header", side_effect=_cookie_for):
            with httpx.Client(transport=httpx.MockTransport(handler),
                             follow_redirects=True) as client:
                response = client.get(BASE + "/private/start",
                                      headers={"Cookie": "script=keep"})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(len(seen), 2)
        self.assertIn("script=keep", seen[0][1])
        self.assertIn("private_sid=private", seen[0][1])
        self.assertIn("public_sid=public", seen[1][1])
        self.assertNotIn("private_sid=private", seen[1][1])

    def test_05_real_async_redirect_rescopes_cookie_for_each_hop(self):
        """使用真實 AsyncClient 重新導向流程確認 Cookie 不會跨路徑外洩。"""
        seen = []

        async def handler(request):
            seen.append((str(request.url), request.headers.get("cookie", "")))
            if request.url.path == "/private/start":
                return httpx.Response(302, headers={"Location": "/public/data"})
            return httpx.Response(200, text="ok")

        async def run():
            with mock.patch.object(monitor, "_browser_state", side_effect=_browser_state), \
                 mock.patch.object(monitor, "_fetch_browser_cookie_header", side_effect=_cookie_for):
                async with httpx.AsyncClient(
                    transport=httpx.MockTransport(handler),
                    follow_redirects=True,
                ) as client:
                    return await client.get(
                        BASE + "/private/start",
                        headers={"Cookie": "script=keep"},
                    )

        response = asyncio.run(run())
        self.assertEqual(response.status_code, 200)
        self.assertEqual(len(seen), 2)
        self.assertIn("script=keep", seen[0][1])
        self.assertIn("private_sid=private", seen[0][1])
        self.assertIn("public_sid=public", seen[1][1])
        self.assertNotIn("private_sid=private", seen[1][1])

    def test_05_sync_challenge_handoff_retries_safe_get(self):
        """模擬人工接管獲准，確認 GET 能以新瀏覽器 Cookie 安全重試。"""
        seen = []

        def handler(request):
            seen.append({
                "cookie": request.headers.get("cookie"),
                "url": str(request.url),
            })
            if len(seen) == 1:
                return httpx.Response(403, headers={"cf-mitigated": "challenge",
                                                    "content-type": "text/html"},
                                      text="Verify you are human")
            return httpx.Response(200, text="ok")

        with mock.patch.object(monitor, "_browser_state", side_effect=_browser_state), \
             mock.patch.object(monitor, "_fetch_browser_cookie_header", side_effect=_cookie_for), \
             mock.patch.object(monitor, "_approved_browser_handoff",
                               return_value={"approved": True}):
            with httpx.Client(transport=httpx.MockTransport(handler)) as client:
                response = client.get(BASE + "/data")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(len(seen), 2)
        self.assertEqual(seen[1]["cookie"], "sid=browser")

    def test_06_post_is_never_replayed_after_challenge(self):
        """確認 POST 遇到驗證頁不會被自動重放。"""
        seen = []

        def handler(request):
            seen.append(request)
            return httpx.Response(403, headers={"cf-mitigated": "challenge",
                                                "content-type": "text/html"},
                                  text="Verify you are human")

        with mock.patch.object(monitor, "_browser_state", side_effect=_browser_state), \
             mock.patch.object(monitor, "_fetch_browser_cookie_header", side_effect=_cookie_for), \
             mock.patch.object(monitor, "_approved_browser_handoff") as handoff:
            with httpx.Client(transport=httpx.MockTransport(handler)) as client:
                response = client.post(BASE + "/submit", content=b"do-not-replay")
        self.assertEqual(response.status_code, 403)
        self.assertEqual(len(seen), 1)
        handoff.assert_not_called()

    def test_07_streaming_response_body_remains_readable(self):
        """確認串流回應不會被診斷流程提前讀取或中斷。"""
        body = b"stream-kept-" * 16

        def handler(request):
            return httpx.Response(403, headers={"cf-mitigated": "challenge",
                                                "content-type": "text/html"},
                                  content=body)

        with mock.patch.object(monitor, "_browser_state", side_effect=_browser_state), \
             mock.patch.object(monitor, "_fetch_browser_cookie_header", side_effect=_cookie_for), \
             mock.patch.object(monitor, "_approved_browser_handoff") as handoff:
            with httpx.Client(transport=httpx.MockTransport(handler)) as client:
                with client.stream("GET", BASE + "/stream") as response:
                    received = b"".join(response.iter_bytes())
        self.assertEqual(received, body)
        handoff.assert_not_called()

    def test_08_async_browser_lookup_does_not_block_event_loop(self):
        """確認非同步 HTTPX 的瀏覽器狀態查詢不阻塞事件迴圈。"""
        def slow_browser_state(host):
            import time
            time.sleep(0.12)
            return _browser_state(host)

        async def handler(request):
            return httpx.Response(200, text="ok")

        async def run():
            with mock.patch.object(monitor, "_browser_state",
                                   side_effect=slow_browser_state), \
                 mock.patch.object(monitor, "_fetch_browser_cookie_header",
                                   side_effect=_cookie_for):
                async with httpx.AsyncClient(transport=httpx.MockTransport(handler)) as client:
                    task = asyncio.create_task(client.get(BASE + "/async"))
                    ticks = 0
                    while not task.done():
                        await asyncio.sleep(0.01)
                        ticks += 1
                    response = await task
                    return response, ticks

        response, ticks = asyncio.run(run())
        self.assertEqual(response.status_code, 200)
        self.assertGreater(ticks, 0, "事件迴圈疑似被同步 Session 查詢阻塞")


def main():
    version = getattr(httpx, "__version__", "unknown")
    print("DroidPy HTTPX 真實套件診斷")
    print("Python 版本：", sys.version.split()[0])
    print("HTTPX 版本：", version)
    print("CI 驗證基準：0.28.1")
    print("測試網路：本機 MockTransport（不連外網）")
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(HttpxApiCompatibilityTests)
    result = unittest.TextTestRunner(verbosity=2).run(suite)
    passed = result.testsRun - len(result.failures) - len(result.errors)
    print("\n診斷摘要：{}/{} 項通過".format(passed, result.testsRun))
    if result.wasSuccessful():
        print("結論：目前 HTTPX 版本通過 DroidPy 同步／非同步整合診斷。")
        print("注意：瀏覽器接管核准由測試模擬；此工具不會登入網站或連接外部網站。")
        return 0
    print("結論：有項目未通過；請複製完整輸出提供給 DroidPy 開發診斷。")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
