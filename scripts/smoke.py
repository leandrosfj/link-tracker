#!/usr/bin/env python3
"""Exercise the local demo without printing authentication cookies or tokens."""
import argparse
import datetime as dt
import http.cookiejar
import json
import os
from pathlib import Path
import subprocess
import time
import urllib.error
import urllib.request
from html.parser import HTMLParser


class MetaParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.values = {}

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "meta" and "name" in attrs:
            self.values[attrs["name"]] = attrs.get("content", "")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, msg, headers, newurl):
        return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default=os.environ.get("BASE_URL", "http://localhost:8080"))
    parser.add_argument("--compose-project", default="link-tracker")
    parser.add_argument("--redis-outage", action="store_true")
    args = parser.parse_args()
    origin = args.base_url.rstrip("/")
    jar = http.cookiejar.CookieJar()
    client = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar), NoRedirect())
    csrf = {}

    def request(method, path, data=None):
        headers = dict(csrf)
        body = None
        if data is not None:
            body = json.dumps(data).encode()
            headers["Content-Type"] = "application/json"
        req = urllib.request.Request(origin + path, data=body, headers=headers, method=method)
        try:
            response = client.open(req, timeout=10)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            raw = response.read().decode()
            result = json.loads(raw) if raw and "json" in response.headers.get("Content-Type", "") else raw
            return response.status, response.headers, result

    status, _, html = request("GET", "/login")
    assert status == 200, ("login page", status)
    meta = MetaParser()
    meta.feed(html)
    csrf[meta.values["_csrf_header"]] = meta.values["_csrf"]
    status, _, _ = request("POST", "/api/auth/login", {"email": "admin@example.com", "password": os.environ.get("DEMO_PASSWORD", "DemoLink2026!")})
    assert status == 200, ("login", status)

    # Authentication rotates CSRF; load the same page the browser opens after login.
    status, _, html = request("GET", "/app")
    assert status == 200, ("workspace page", status)
    meta = MetaParser()
    meta.feed(html)
    csrf[meta.values["_csrf_header"]] = meta.values["_csrf"]

    def create(name):
        status, _, link = request("POST", "/api/links", {"name": name, "destinationUrl": "https://example.com/products?offer=demo", "utmSource": "newsletter", "utmMedium": "email", "utmCampaign": "smoke-test", "expiresAt": None})
        assert status == 201, ("create", status, link)
        return link

    link = create("Smoke test link")
    code = "/" + link["code"]
    status, headers, _ = request("HEAD", code)
    assert status == 302 and headers.get("Cache-Control") == "no-store", ("HEAD", status)
    for _ in range(2):
        status, headers, _ = request("GET", code)
        assert status == 302, ("redirect", status)
        assert headers["Location"] == "https://example.com/products?offer=demo&utm_source=newsletter&utm_medium=email&utm_campaign=smoke-test"

    today = dt.datetime.now(dt.timezone.utc).date()
    stats_path = f"/api/links/{link['id']}/stats?from={today}&to={today + dt.timedelta(days=1)}"
    deadline = time.monotonic() + 8
    while True:
        status, _, stats = request("GET", stats_path)
        assert status == 200, ("statistics", status)
        if stats["total"] == 2:
            break
        assert time.monotonic() < deadline, ("persisted clicks", stats)
        time.sleep(0.2)

    outage_verified = False
    if args.redis_outage:
        root = Path(__file__).resolve().parents[1]
        command = ["docker", "compose", "-p", args.compose_project]
        try:
            subprocess.run(command + ["stop", "redis"], cwd=root, check=True, capture_output=True, text=True)
            assert request("GET", code)[0] == 302, "cached code failed with Redis stopped"
            uncached = create("Smoke cache outage")
            assert request("GET", "/" + uncached["code"])[0] == 302, "uncached code failed with Redis stopped"
            assert request("GET", "/actuator/health")[0] == 200
            status, _, _ = request("PATCH", "/api/links/" + uncached["id"], {"active": False})
            assert status == 200
            outage_verified = True
        finally:
            subprocess.run(command + ["start", "--wait", "redis"], cwd=root, check=True, capture_output=True, text=True)

    status, _, _ = request("PATCH", "/api/links/" + link["id"], {"active": False})
    assert status == 200, ("deactivate", status)
    deadline = time.monotonic() + 8
    while request("GET", code)[0] != 410:
        assert time.monotonic() < deadline, "deactivated link remained available"
        time.sleep(0.2)
    assert request("POST", "/api/auth/logout")[0] == 204
    print(json.dumps({"login": "passed", "redirect_and_head": "passed", "persisted_clicks": 2, "redis_stopped": "passed" if outage_verified else "not requested", "deactivation": "passed", "logout": "passed"}, indent=2))


if __name__ == "__main__":
    main()
