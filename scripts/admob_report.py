#!/usr/bin/env python3
"""Read AdMob account and network-report data using OAuth2 GitHub Actions secrets.

No credentials are stored in the repository. Results are written only to the
workflow workspace and uploaded as a private workflow artifact.
"""
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import date, timedelta
from pathlib import Path

TOKEN_URL = "https://oauth2.googleapis.com/token"
API_ROOT = "https://admob.googleapis.com/v1"


def required(name: str) -> str:
    value = os.environ.get(name, "").strip()
    if not value:
        raise RuntimeError(f"Missing required environment variable: {name}")
    return value


def request_json(url: str, *, method: str = "GET", data=None, token: str):
    body = None if data is None else json.dumps(data).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        method=method,
        headers={
            "Authorization": f"Bearer {token}",
            "Accept": "application/json",
            "Content-Type": "application/json",
        },
    )
    try:
        with urllib.request.urlopen(req, timeout=60) as response:
            return json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"AdMob API returned HTTP {exc.code}: {detail[:1500]}") from exc


def main():
    client_id = required("ADMOB_CLIENT_ID")
    client_secret = required("ADMOB_CLIENT_SECRET")
    refresh_token = required("ADMOB_REFRESH_TOKEN")
    publisher_id = required("ADMOB_PUBLISHER_ID")

    token_data = urllib.parse.urlencode({
        "client_id": client_id,
        "client_secret": client_secret,
        "refresh_token": refresh_token,
        "grant_type": "refresh_token",
    }).encode("utf-8")
    token_req = urllib.request.Request(
        TOKEN_URL,
        data=token_data,
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(token_req, timeout=30) as response:
            access_token = json.loads(response.read().decode("utf-8"))["access_token"]
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"Google OAuth token refresh failed (HTTP {exc.code}): {detail[:1000]}") from exc

    accounts = request_json(f"{API_ROOT}/accounts", token=access_token)
    end = date.today() - timedelta(days=1)
    start = end
    start_env = os.environ.get("ADMOB_REPORT_START_DATE", "").strip()
    end_env = os.environ.get("ADMOB_REPORT_END_DATE", "").strip()
    if start_env:
        start = date.fromisoformat(start_env)
    if end_env:
        end = date.fromisoformat(end_env)
    if start > end:
        raise RuntimeError("ADMOB_REPORT_START_DATE must be on or before ADMOB_REPORT_END_DATE")

    report_body = {
        "reportSpec": {
            "dateRange": {
                "startDate": {"year": start.year, "month": start.month, "day": start.day},
                "endDate": {"year": end.year, "month": end.month, "day": end.day},
            },
            "dimensions": ["DATE", "APP", "AD_UNIT"],
            "metrics": ["ESTIMATED_EARNINGS", "IMPRESSIONS", "CLICKS", "MATCHED_REQUESTS"],
            "localizationSettings": {"currencyCode": "USD", "languageCode": "en-US"},
        }
    }
    report = request_json(
        f"{API_ROOT}/accounts/{publisher_id}/networkReport:generate",
        method="POST",
        data=report_body,
        token=access_token,
    )

    out = Path("admob-output")
    out.mkdir(exist_ok=True)
    (out / "accounts.json").write_text(json.dumps(accounts, indent=2), encoding="utf-8")
    (out / "network-report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(f"AdMob API connection successful. Report period: {start.isoformat()} to {end.isoformat()}")
    print("Report files created in admob-output/ (no OAuth tokens are written).")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        sys.exit(1)
