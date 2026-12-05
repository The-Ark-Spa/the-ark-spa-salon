#!/usr/bin/env python3
"""Validate the public website content contract used by Website, Web Admin and Owner App."""
import json
import re
from pathlib import Path

path = Path(__file__).resolve().parents[1] / "data" / "site-content.json"
try:
    data = json.loads(path.read_text(encoding="utf-8"))
except Exception as exc:
    raise SystemExit(f"FAIL: site-content.json is not valid JSON: {exc}")

def require(condition, message):
    if not condition:
        raise SystemExit("FAIL: " + message)

for key in ("menu", "offers", "gallery", "brand", "hero", "bookingMode"):
    require(key in data and data[key] is not None, f"required field missing: {key}")
for key in ("menu", "offers", "gallery"):
    require(isinstance(data[key], list), f"{key} must be an array")
require(isinstance(data["brand"], dict), "brand must be an object")
require(isinstance(data["hero"], dict), "hero must be an object")
require(isinstance(data["bookingMode"], str) and data["bookingMode"].strip(), "bookingMode must be non-empty")
for key in ("phone", "whatsapp"):
    require(re.fullmatch(r"[0-9]{10}", str(data.get(key, ""))) is not None,
            f"{key} must contain exactly 10 digits")
for index, service in enumerate(data["menu"], 1):
    require(isinstance(service, dict), f"menu entry {index} must be an object")
    require(str(service.get("name", "")).strip(), f"menu entry {index} has no name")
    require(str(service.get("category", "")).strip(), f"menu entry {index} has no category")
for index, image in enumerate(data["gallery"], 1):
    require(isinstance(image, str) and image.strip(), f"gallery entry {index} must be a non-empty path or URL")
for index, offer in enumerate(data["offers"], 1):
    require(isinstance(offer, dict), f"offer entry {index} must be an object")
    require(offer.get("type") in ("percentage", "special"), f"offer entry {index} has unsupported type")
    scope = offer.get("scopeType", "all")
    require(scope in ("all", "category", "services"), f"offer entry {index} has unsupported scope")
    if offer["type"] == "percentage":
        percent = offer.get("percent")
        require(isinstance(percent, (int, float)) and not isinstance(percent, bool)
                and float(percent).is_integer() and 1 <= percent <= 100,
                f"offer entry {index} percentage must be a whole number from 1 to 100")
    else:
        rate = offer.get("rate")
        require(isinstance(rate, (int, float)) and not isinstance(rate, bool) and rate > 0,
                f"offer entry {index} special rate must be greater than zero")
    if scope == "category":
        require(str(offer.get("category", "")).strip(), f"offer entry {index} needs a category")
    if scope == "services":
        require(isinstance(offer.get("serviceNames"), list) and len(offer["serviceNames"]) > 0,
                f"offer entry {index} needs at least one service name")

print(f"PASS: public content contract valid ({len(data['menu'])} services, {len(data['offers'])} offers, {len(data['gallery'])} gallery paths).")
